package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P09 — revenue cancelled-collected (F-01, F-04 backend, BR-26) trên HTTP thật (MockMvc, H2).
 * 8 case theo 06-ke-hoach-test.md §3.9:
 * 1) vé CONFIRMED chưa thu không vào collectedRevenue;
 * 2) vé CONFIRMED đã thu 220.000 → collectedRevenue=220.000, collectedTickets=1;
 * 3) admin hủy chuyến sau khi thu → collectedRevenue vẫn 220.000, cancelledCollectedRevenue=220.000, cancelledCollectedTickets=1;
 * 4) vé CANCELLED chưa thu không vào cancelled-collected;
 * 5) nhiều chuyến, lọc theo tháng → chỉ tính đúng kỳ;
 * 6) tổng theo ngày (daily) khớp tổng tháng;
 * 7) vé EXPIRED không tính vào collected;
 * 8) collectionRate có mẫu số là vé CONFIRMED (số cụ thể).
 */
class RevenueCancelledCollectedTest extends AbstractAnhApiIntegrationTest {

    private final ZoneId hcm = ZoneId.of("Asia/Ho_Chi_Minh");

    private JsonNode report(Trip trip, String from, String to) throws Exception {
        String url = "/bus-companies/" + company.getId() + "/reports/revenue/overview?from=" + from + "&to=" + to;
        return getJson(url, adminToken).path("wsResponse");
    }

    private Trip tripOn(String code, java.time.LocalDate date) {
        OffsetDateTime departure = date.atTime(9, 0).atZone(hcm).toOffsetDateTime();
        Trip trip = newTrip(code, departure, TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        snapshotSeats(trip, "A1", "A2", "A3", "A4");
        return trip;
    }

    private Ticket confirmedTicket(Trip trip, String seatCode, boolean collected, long amount) {
        UserAccount customer = saveUser("Khách P09");
        Booking booking = saveBookingEntity(trip, customer, BookingStatus.CONFIRMED);
        Ticket ticket = saveTicketEntity(booking, seatOf(trip, seatCode), TicketStatus.CONFIRMED, trip.getFareAmount());
        if (collected) {
            saveCollection(ticket, amount);
        }
        return ticket;
    }

    private String ymd(java.time.LocalDate d) {
        return d.toString();
    }

    @Test
    void case01_confirmedTicketNotCollected_isNotInCollectedRevenue() throws Exception {
        java.time.LocalDate d = java.time.LocalDate.of(2026, 10, 5);
        Trip trip = tripOn("R1-" + unique, d);
        confirmedTicket(trip, "A1", false, 0);

        JsonNode analytics = report(trip, ymd(d), ymd(d)).path("report").path("analytics");

        assertThat(analytics.path("collectedRevenue").asLong()).isZero();
        assertThat(analytics.path("collectedTickets").asLong()).isZero();
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isZero();
        assertThat(analytics.path("cancelledCollectedTickets").asLong()).isZero();
        assertThat(analytics.path("bookedTickets").asLong()).isEqualTo(1);
    }

    @Test
    void case02_confirmedTicketCollected220k_isCountedInCollectedRevenue() throws Exception {
        java.time.LocalDate d = java.time.LocalDate.of(2026, 10, 6);
        Trip trip = tripOn("R2-" + unique, d);
        confirmedTicket(trip, "A1", true, 220_000L);

        JsonNode analytics = report(trip, ymd(d), ymd(d)).path("report").path("analytics");

        assertThat(analytics.path("collectedRevenue").asLong()).isEqualTo(220_000L);
        assertThat(analytics.path("collectedTickets").asLong()).isEqualTo(1);
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isZero();
        assertThat(analytics.path("cancelledCollectedTickets").asLong()).isZero();
    }

    @Test
    void case03_adminCancelsTripAfterCollect_keepsCollectedRevenueAndReportsCancelledCollected() throws Exception {
        java.time.LocalDate d = java.time.LocalDate.of(2026, 10, 7);
        Trip trip = tripOn("R3-" + unique, d);
        confirmedTicket(trip, "A1", true, 220_000L);
        confirmedTicket(trip, "A2", true, 220_000L);
        confirmedTicket(trip, "A3", false, 0);

        var cancelRes = postJson("/bus-companies/" + company.getId() + "/trips/" + trip.getId() + "/cancel",
                adminToken, "{\"wsRequest\":{\"reason\":\"Nhà xe hủy chuyến để hoàn tiền thủ công\"}}");
        assertThat(cancelRes.getResponse().getStatus()).isEqualTo(200);
        assertThat(tripRepository.findById(trip.getId()).orElseThrow().getStatus()).isEqualTo(TripStatus.CANCELLED);

        JsonNode analytics = report(trip, ymd(d), ymd(d)).path("report").path("analytics");

        assertThat(analytics.path("collectedRevenue").asLong()).isEqualTo(440_000L);
        assertThat(analytics.path("collectedTickets").asLong()).isEqualTo(2);
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isEqualTo(440_000L);
        assertThat(analytics.path("cancelledCollectedTickets").asLong()).isEqualTo(2);
        assertThat(analytics.path("cancelledTickets").asLong()).isEqualTo(3);
        assertThat(analytics.path("bookedTickets").asLong()).isZero();
    }

    @Test
    void case04_cancelledTicketNotCollected_isNotInCancelledCollected() throws Exception {
        java.time.LocalDate d = java.time.LocalDate.of(2026, 10, 8);
        Trip trip = tripOn("R4-" + unique, d);
        UserAccount customer = saveUser("Khách P09-cancel");
        Booking booking = saveBookingEntity(trip, customer, BookingStatus.CANCELLED);
        saveTicketEntity(booking, seatOf(trip, "A1"), TicketStatus.CANCELLED, 150_000L);

        JsonNode analytics = report(trip, ymd(d), ymd(d)).path("report").path("analytics");

        assertThat(analytics.path("collectedRevenue").asLong()).isZero();
        assertThat(analytics.path("collectedTickets").asLong()).isZero();
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isZero();
        assertThat(analytics.path("cancelledCollectedTickets").asLong()).isZero();
        assertThat(analytics.path("cancelledTickets").asLong()).isEqualTo(1);
    }

    @Test
    void case05_multipleTrips_filterByMonthCountsOnlyThatPeriod() throws Exception {
        java.time.LocalDate insideFirst = java.time.LocalDate.of(2026, 9, 12);
        java.time.LocalDate insideSecond = java.time.LocalDate.of(2026, 9, 20);
        java.time.LocalDate otherMonth = java.time.LocalDate.of(2026, 10, 3);

        Trip sep1 = tripOn("R5A-" + unique, insideFirst);
        confirmedTicket(sep1, "A1", true, 200_000L);
        confirmedTicket(sep1, "A2", false, 0);
        sep1.setStatus(TripStatus.CANCELLED);
        sep1.setSalesStatus(TripSalesStatus.CLOSED);
        sep1.setCancelledAt(OffsetDateTime.now(ZoneOffset.UTC));
        sep1.setCancellationReason("Hủy");
        tripRepository.saveAndFlush(sep1);
        ticketRepository.findAllByTripIdAndStatuses(sep1.getId(), List.of(TicketStatus.CONFIRMED))
                .forEach(t -> {
                    t.setStatus(TicketStatus.CANCELLED);
                    ticketRepository.saveAndFlush(t);
                });

        Trip sep2 = tripOn("R5B-" + unique, insideSecond);
        confirmedTicket(sep2, "A1", true, 100_000L);
        confirmedTicket(sep2, "A2", false, 0);

        Trip oct = tripOn("R5C-" + unique, otherMonth);
        confirmedTicket(oct, "A1", true, 999_000L);

        JsonNode sepReport = report(sep1, "2026-09-01", "2026-09-30").path("report").path("analytics");
        assertThat(sepReport.path("collectedRevenue").asLong()).isEqualTo(300_000L);
        assertThat(sepReport.path("collectedTickets").asLong()).isEqualTo(2);
        assertThat(sepReport.path("cancelledCollectedRevenue").asLong()).isEqualTo(200_000L);
        assertThat(sepReport.path("cancelledCollectedTickets").asLong()).isEqualTo(1);

        JsonNode octReport = report(oct, "2026-10-01", "2026-10-31").path("report").path("analytics");
        assertThat(octReport.path("collectedRevenue").asLong()).isEqualTo(999_000L);
        assertThat(octReport.path("cancelledCollectedRevenue").asLong()).isZero();
    }

    @Test
    void case06_dailyCollectionTotalsMatchMonthlyTotals() throws Exception {
        java.time.LocalDate day1 = java.time.LocalDate.of(2026, 11, 10);
        java.time.LocalDate day2 = java.time.LocalDate.of(2026, 11, 15);
        Trip t1 = tripOn("R6A-" + unique, day1);
        Ticket paid1 = confirmedTicket(t1, "A1", true, 150_000L);
        Ticket paid2 = confirmedTicket(t1, "A2", true, 150_000L);
        Trip t2 = tripOn("R6B-" + unique, day2);
        Ticket cancelledPaid = confirmedTicket(t2, "A1", true, 150_000L);
        t2.setStatus(TripStatus.CANCELLED);
        t2.setSalesStatus(TripSalesStatus.CLOSED);
        t2.setCancelledAt(OffsetDateTime.now(ZoneOffset.UTC));
        t2.setCancellationReason("Hủy");
        tripRepository.saveAndFlush(t2);
        cancelledPaid.setStatus(TicketStatus.CANCELLED);
        ticketRepository.saveAndFlush(cancelledPaid);

        JsonNode reportNode = report(t1, "2026-11-01", "2026-11-30");
        JsonNode analytics = reportNode.path("report").path("analytics");

        long dailySum = 0;
        long dailyCount = 0;
        for (JsonNode day : analytics.path("daily")) {
            dailySum += day.path("collectedRevenue").asLong();
            dailyCount += day.path("collectedTickets").asLong();
        }
        assertThat(dailySum).isEqualTo(analytics.path("collectedRevenue").asLong());
        assertThat(dailyCount).isEqualTo(analytics.path("collectedTickets").asLong());

        // Month bucket: 2 collected tickets on the first trip (cancelled trip belongs to the same month,
        // its CANCELLED tickets are not in `tickets`/matching period so it only shows once and is excluded
        // from the daily buckets exactly like the monthly sum)
        assertThat(analytics.path("daily").size()).isEqualTo(30);
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isEqualTo(150_000L);
        assertThat(analytics.path("cancelledCollectedTickets").asLong()).isEqualTo(1);

        // Day of the cancelled trip: its collection is included in daily and monthly equally (consistency 6.6)
        JsonNode cancelledDayBucket = analytics.path("daily").get(14);
        assertThat(cancelledDayBucket.path("date").asString()).isEqualTo("2026-11-15");
        assertThat(cancelledDayBucket.path("collectedRevenue").asLong()).isEqualTo(150_000L);
        assertThat(cancelledDayBucket.path("collectedTickets").asLong()).isEqualTo(1);

        // Day of the first trip: two tickets 150.000 each
        JsonNode day1Bucket = analytics.path("daily").get(9);
        assertThat(day1Bucket.path("date").asString()).isEqualTo("2026-11-10");
        assertThat(day1Bucket.path("collectedRevenue").asLong()).isEqualTo(300_000L);
        assertThat(day1Bucket.path("collectedTickets").asLong()).isEqualTo(2);

        // Narrower period (only the first trip's day): still consistent day sum == period total
        JsonNode narrow = report(t1, "2026-11-10", "2026-11-10").path("report").path("analytics");
        assertThat(narrow.path("collectedRevenue").asLong()).isEqualTo(300_000L);
        assertThat(narrow.path("daily").get(0).path("collectedRevenue").asLong()).isEqualTo(300_000L);
        assertThat(paid1.getFareAmount()).isEqualTo(150_000L);
        assertThat(paid2.getFareAmount()).isEqualTo(150_000L);
    }

    @Test
    void case07_expiredTicketNotCollected_isNotCounted() throws Exception {
        java.time.LocalDate d = java.time.LocalDate.of(2026, 12, 1);
        Trip trip = tripOn("R7-" + unique, d);
        UserAccount customer = saveUser("Khách P09-expired");
        Booking booking = saveBookingEntity(trip, customer, BookingStatus.EXPIRED);
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        bookingRepository.saveAndFlush(booking);
        saveTicketEntity(booking, seatOf(trip, "A1"), TicketStatus.EXPIRED, 150_000L);

        JsonNode analytics = report(trip, ymd(d), ymd(d)).path("report").path("analytics");

        assertThat(analytics.path("collectedRevenue").asLong()).isZero();
        assertThat(analytics.path("collectedTickets").asLong()).isZero();
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isZero();
        assertThat(analytics.path("cancelledTickets").asLong()).isZero();
    }

    @Test
    void case08_collectionRate_usesConfirmedTicketsAsDenominator() throws Exception {
        java.time.LocalDate d = java.time.LocalDate.of(2026, 12, 2);
        Trip trip = tripOn("R8-" + unique, d);
        confirmedTicket(trip, "A1", true, 150_000L);
        confirmedTicket(trip, "A2", false, 0);
        confirmedTicket(trip, "A3", true, 150_000L);
        confirmedTicket(trip, "A4", false, 0);
        // A cancelled-but-collected ticket must not change collectionRate (denominator = confirmed tickets)
        UserAccount customer = saveUser("Khách P09-rate");
        Booking cancelledBooking = saveBookingEntity(trip, customer, BookingStatus.CANCELLED);
        // uk_tickets_active_seat only covers HOLDING/CONFIRMED rows, so a CANCELLED ticket may reference seat A1
        Ticket cancelledPaid = saveTicketEntity(cancelledBooking, seatOf(trip, "A1"), TicketStatus.CANCELLED, 150_000L);
        saveCollection(cancelledPaid, 150_000L);

        JsonNode analytics = report(trip, ymd(d), ymd(d)).path("report").path("analytics");

        assertThat(analytics.path("bookedTickets").asLong()).isEqualTo(4);
        assertThat(analytics.path("collectedTickets").asLong()).isEqualTo(3);
        assertThat(analytics.path("collectionRate").asDouble()).isEqualTo(50.0);
        assertThat(analytics.path("collectedRevenue").asLong()).isEqualTo(450_000L);
        assertThat(analytics.path("cancelledCollectedRevenue").asLong()).isEqualTo(150_000L);
    }
}
