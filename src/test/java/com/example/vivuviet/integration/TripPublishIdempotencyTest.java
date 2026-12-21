package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.trip.AssignTripRequest;
import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P08 — publish idempotent & availableSeats sống (BUG-11, F-11, TC-VAL-09) và concurrent publish (F-02).
 * 1) 4 ghế, đặt 2 vé → publish lần 1 → availableSeats = 2.
 * 2) Publish lần 2 → vẫn 2 (không reset về 4).
 * 3) Cancelled 1 vé → availableSeats mở lại = 3.
 * 4) Vé HOLDING hết hạn → ghế mở lại.
 * 5) 2 DRAFT trùng giờ publish đồng thời → đúng 1 thành công, 1 nhận 409.
 */
class TripPublishIdempotencyTest extends AbstractAnhApiIntegrationTest {

    private Trip draftWithAssignments(String code, OffsetDateTime departure) {
        Trip draft = newTrip(code, departure, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        assignVehicleRaw(draft, vehicle);
        assignDriverRaw(draft, driverProfile);
        snapshotSeats(draft, "A1", "A2", "A3", "A4");
        return draft;
    }

    private void placeActiveTickets(Trip trip, int count) {
        UserAccount customer = saveUser("Khách P08-publish");
        Booking booking = saveBookingEntity(trip, customer, BookingStatus.CONFIRMED);
        var seats = tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId());
        for (int i = 0; i < count; i++) {
            saveTicketEntity(booking, seats.get(i), TicketStatus.CONFIRMED, trip.getFareAmount());
        }
    }

    @Test
    void case05_publishFirstTimeWith2ActiveTickets_availableSeatsIs2() {
        Trip draft = draftWithAssignments("PUB1-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(5));
        placeActiveTickets(draft, 2);
        assertThat(draft.getStatus()).isEqualTo(TripStatus.DRAFT);

        TripResponse published = tripService.publishTrip(company.getId(), draft.getId(), admin);

        assertThat(published.getStatus()).isEqualTo(TripStatus.SCHEDULED);
        assertThat(published.getSalesStatus()).isEqualTo(TripSalesStatus.OPEN);
        assertThat(published.getTotalSeats()).isEqualTo(4);
        assertThat(published.getAvailableSeats()).isEqualTo(2);
        assertThat(published.getSeatSummary().getConfirmedSeats()).isEqualTo(2);
        assertThat(published.getSeatSummary().getAvailableSeats()).isEqualTo(2);
    }

    @Test
    void case06_publishSecondTime_keepsAvailableSeats2DoesNotResetTo4() {
        Trip draft = draftWithAssignments("PUB2-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(5));
        placeActiveTickets(draft, 2);
        TripResponse first = tripService.publishTrip(company.getId(), draft.getId(), admin);
        assertThat(first.getAvailableSeats()).isEqualTo(2);
        OffsetDateTime firstUpdatedAt = tripRepository.findById(draft.getId()).orElseThrow().getUpdatedAt();

        TripResponse second = tripService.publishTrip(company.getId(), draft.getId(), admin);

        assertThat(second.getStatus()).isEqualTo(TripStatus.SCHEDULED);
        assertThat(second.getSalesStatus()).isEqualTo(TripSalesStatus.OPEN);
        assertThat(second.getTotalSeats()).isEqualTo(4);
        assertThat(second.getAvailableSeats()).isEqualTo(2);
        assertThat(second.getSeatSummary().getConfirmedSeats()).isEqualTo(2);
        assertThat(second.getSeatSummary().getHeldSeats()).isZero();
        assertThat(second.getSeatSummary().getAvailableSeats()).isEqualTo(2);
        assertThat(tripRepository.findById(draft.getId()).orElseThrow().getUpdatedAt()).isEqualTo(firstUpdatedAt);
    }

    @Test
    void case07_cancelOneTicketAfterPublish_reopensSeatTo3() {
        Trip draft = draftWithAssignments("PUB3-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(5));
        placeActiveTickets(draft, 2);
        tripService.publishTrip(company.getId(), draft.getId(), admin);
        assertThat(tripService.publishTrip(company.getId(), draft.getId(), admin).getAvailableSeats()).isEqualTo(2);

        var tickets = ticketRepository.findAllByTripIdAndStatuses(draft.getId(),
                java.util.List.of(TicketStatus.CONFIRMED));
        assertThat(tickets).hasSize(2);
        var firstTicket = tickets.get(0);
        Booking ticketBooking = bookingRepository.findById(firstTicket.getBooking().getId()).orElseThrow();
        ticketBooking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.saveAndFlush(ticketBooking);
        firstTicket.setStatus(TicketStatus.CANCELLED);
        ticketRepository.saveAndFlush(firstTicket);

        TripResponse afterCancel = tripService.publishTrip(company.getId(), draft.getId(), admin);

        assertThat(afterCancel.getAvailableSeats()).isEqualTo(3);
        assertThat(afterCancel.getSeatSummary().getConfirmedSeats()).isEqualTo(1);
    }

    @Test
    void case09_holdingTicketExpired_releasesSeatAndAvailableSeatsIsCorrect() {
        Trip draft = draftWithAssignments("PUB4-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(5));
        UserAccount customer = saveUser("Khách P08-hold");
        Booking booking = saveBookingEntity(draft, customer, BookingStatus.HOLDING);
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        bookingRepository.saveAndFlush(booking);
        var seatA1 = seatOf(draft, "A1");
        saveTicketEntity(booking, seatA1, TicketStatus.HOLDING, draft.getFareAmount());
        // One confirmed ticket still occupies a seat
        UserAccount customer2 = saveUser("Khách P08-conf");
        Booking confirmed = saveBookingEntity(draft, customer2, BookingStatus.CONFIRMED);
        saveTicketEntity(confirmed, seatOf(draft, "A2"), TicketStatus.CONFIRMED, draft.getFareAmount());

        TripResponse published = tripService.publishTrip(company.getId(), draft.getId(), admin);

        assertThat(published.getTotalSeats()).isEqualTo(4);
        assertThat(published.getAvailableSeats()).isEqualTo(3);
        assertThat(published.getSeatSummary().getConfirmedSeats()).isEqualTo(1);
        assertThat(published.getSeatSummary().getHeldSeats()).isZero();
        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.EXPIRED);
        assertThat(ticketRepository.findAllByTripIdAndStatuses(draft.getId(),
                java.util.List.of(TicketStatus.HOLDING, TicketStatus.CONFIRMED))).hasSize(1);
    }

    @Test
    void publishViaHttp_returnsLiveAvailableSeats() throws Exception {
        Trip draft = draftWithAssignments("PUB5-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(6));
        placeActiveTickets(draft, 1);

        MvcResult res = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/bus-companies/" + company.getId() + "/trips/" + draft.getId() + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        var body = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(body.path("wsResponse").path("availableSeats").asInt()).isEqualTo(3);
        assertThat(body.path("wsResponse").path("status").asString()).isEqualTo("SCHEDULED");

        MvcResult again = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/bus-companies/" + company.getId() + "/trips/" + draft.getId() + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andReturn();
        assertThat(again.getResponse().getStatus()).isEqualTo(200);
        assertThat(objectMapper.readTree(again.getResponse().getContentAsString())
                .path("wsResponse").path("availableSeats").asInt()).isEqualTo(3);
    }

    @Test
    void case08_concurrentPublishOfTwoOverlappingDrafts_exactlyOneSucceedsOneGets409() throws Exception {
        OffsetDateTime base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(7);
        Trip d1 = newTrip("CC1-" + unique, base, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        Trip d2 = newTrip("CC2-" + unique, base.plusMinutes(30), TripStatus.DRAFT, TripSalesStatus.CLOSED);
        for (Trip d : List.of(d1, d2)) {
            AssignTripRequest req = new AssignTripRequest();
            req.setVehicleId(vehicle.getId());
            req.setDriverId(driverUser.getId());
            tripService.assignTrip(company.getId(), d.getId(), req, admin);
        }

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (Trip d : List.of(d1, d2)) {
                futures.add(pool.submit(() -> {
                    try {
                        ready.countDown();
                        start.await(5, TimeUnit.SECONDS);
                        TripResponse res = tripService.publishTrip(company.getId(), d.getId(), admin);
                        if (res.getStatus() == TripStatus.SCHEDULED) success.incrementAndGet();
                    } catch (com.example.vivuviet.exception.ApplicationException ex) {
                        if (ex.getHttpStatus() == org.springframework.http.HttpStatus.CONFLICT) conflict.incrementAndGet();
                        else unexpected.add(ex);
                    } catch (Throwable ex) {
                        unexpected.add(ex);
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        unexpected.forEach(Throwable::printStackTrace);
        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(1);
        long openCount = List.of(d1, d2).stream()
                .map(t -> tripRepository.findById(t.getId()).orElseThrow())
                .filter(t -> t.getStatus() == TripStatus.SCHEDULED && t.getSalesStatus() == TripSalesStatus.OPEN)
                .count();
        assertThat(openCount).isEqualTo(1);
        long draftCount = List.of(d1, d2).stream()
                .map(t -> tripRepository.findById(t.getId()).orElseThrow())
                .filter(t -> t.getStatus() == TripStatus.DRAFT && t.getSalesStatus() == TripSalesStatus.CLOSED)
                .count();
        assertThat(draftCount).isEqualTo(1);
    }
}
