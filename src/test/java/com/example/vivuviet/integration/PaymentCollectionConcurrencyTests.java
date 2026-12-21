package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.driver.CollectPaymentRequest;
import com.example.vivuviet.dto.response.booking.TicketResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.driver.DriverService;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P11 (F-29, F-41, TC-VAL-05, quyết định D6) trên PostgreSQL 16 thật (Testcontainers):
 * 1) Hai request đồng thời thu đúng giá 1 vé → 1 insert + 1 idempotent, cả 2 thành công, không 500,
 *    không tạo 2 collection (khóa PESSIMISTIC_WRITE trên Ticket).
 * 2) Thu lệch giá / thu lại khác tiền / vé chưa xác nhận → 409, không tạo collection.
 */
class PaymentCollectionConcurrencyTests extends AbstractPostgresIntegrationTest {

    @Autowired private DriverService driverService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private UserAccount driverUser;
    private Trip trip;
    private long fare;

    @BeforeEach
    void setUp() {
        BusCompany company = saveCompany("P11 Concurrency");
        UserAccount admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Area origin = saveArea("Hà Nội");
        Area destination = saveArea("Hải Phòng");
        Route route = saveRoute(company, origin, destination);
        Vehicle vehicle = saveVehicle(company, 4, "C1", "C2", "C3", "C4");
        trip = saveTrip(route, "P11-" + uniqueSuffix(),
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        snapshotSeats(trip, vehicle, "C1", "C2", "C3", "C4");
        fare = trip.getFareAmount();
    }

    private TripSeat seatForCode(String code) {
        return tripSeatRepository.findAll().stream()
                .filter(s -> s.getTrip().getId().equals(trip.getId()) && s.getSeatCode().equals(code))
                .findFirst()
                .orElseThrow();
    }

    private Ticket createTicket(String seatCode, TicketStatus status) {
        UserAccount customer = saveUser("Khách P11");
        BookingStatus bookingStatus = status == TicketStatus.CONFIRMED ? BookingStatus.CONFIRMED : BookingStatus.HOLDING;
        Booking booking = saveBooking(trip, customer, bookingStatus,
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        return saveTicket(booking, seatForCode(seatCode), status, fare);
    }

    private CollectPaymentRequest request(long amount) {
        CollectPaymentRequest req = new CollectPaymentRequest();
        req.setCollectedAmount(amount);
        return req;
    }

    private int countCollections(UUID ticketId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from ticket_collections where ticket_id = ?", Integer.class, ticketId);
        return count == null ? 0 : count;
    }

    @Test
    void twoConcurrentCollectRequestsSameFare_bothSucceedAndOnlyOneRowInserted() throws Exception {
        Ticket ticket = createTicket("C1", TicketStatus.CONFIRMED);

        int threads = 2;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        List<TicketResponse> responses = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    try {
                        ready.countDown();
                        start.await(5, TimeUnit.SECONDS);
                        responses.add(driverService.collectPayment(
                                driverUser, trip.getId(), ticket.getId(), request(fare)));
                        success.incrementAndGet();
                    } catch (ApplicationException ex) {
                        if (ex.getHttpStatus() != HttpStatus.CONFLICT) {
                            unexpected.add(ex);
                        }
                    } catch (Throwable ex) {
                        unexpected.add(ex);
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        unexpected.forEach(Throwable::printStackTrace);
        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(2);
        assertThat(responses).hasSize(2);
        assertThat(responses).allSatisfy(r -> {
            assertThat(r.getPaymentCollected()).isTrue();
            assertThat(r.getCollectedAmount()).isEqualTo(fare);
        });
        assertThat(countCollections(ticket.getId())).isEqualTo(1);
    }

    @Test
    void collectPayment_amountBelowFare_throwsConflictAndInsertsNoCollection() {
        Ticket ticket = createTicket("C2", TicketStatus.CONFIRMED);

        assertThatThrownBy(() -> driverService.collectPayment(
                driverUser, trip.getId(), ticket.getId(), request(1_000L)))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Số tiền thu phải bằng giá vé " + fare + "đ");
        assertThat(countCollections(ticket.getId())).isZero();
    }

    @Test
    void collectPayment_repeatSameFare_isIdempotentAndDifferentAmountConflicts() {
        Ticket ticket = createTicket("C3", TicketStatus.CONFIRMED);

        TicketResponse first = driverService.collectPayment(driverUser, trip.getId(), ticket.getId(), request(fare));
        TicketResponse second = driverService.collectPayment(driverUser, trip.getId(), ticket.getId(), request(fare));
        assertThat(second.getCollectedAt()).isEqualTo(first.getCollectedAt());
        assertThat(countCollections(ticket.getId())).isEqualTo(1);

        assertThatThrownBy(() -> driverService.collectPayment(
                driverUser, trip.getId(), ticket.getId(), request(fare - 1_000L)))
                .isInstanceOf(ApplicationException.class);
        assertThat(countCollections(ticket.getId())).isEqualTo(1);
    }

    @Test
    void collectPayment_nonConfirmedTicket_throwsConflict() {
        Ticket holding = createTicket("C4", TicketStatus.HOLDING);

        assertThatThrownBy(() -> driverService.collectPayment(
                driverUser, trip.getId(), holding.getId(), request(fare)))
                .isInstanceOf(ApplicationException.class);
        assertThat(countCollections(holding.getId())).isZero();
    }
}
