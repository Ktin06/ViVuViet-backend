package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BE-P07 — phần quy tắc hủy đơn & lý do hủy phía Khách/Admin (F-01, F-06, F-42, TC-CAN-02..06, TC-VAL-06).
 * Case 1–11 trong 06-ke-hoach-test.md §3.7; case 12–14 nằm ở TripCancelValidationIntegrationTests.
 */
class BookingCancelRulesIntegrationTests extends AbstractBookingCancelIntegrationTest {

    @Test
    void case01_customerCancelsHoldingBooking_returns200CancelledAndReleasesSeat() throws Exception {
        String bookingId = createBooking(false, seatA1);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Khách đổi ý\""), true);
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(objectMapper.readTree(res.getResponse().getContentAsString()).path("wsResponse").path("status").asString())
                .isEqualTo("CANCELLED");

        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledAt()).isNotNull();
        assertThat(booking.getCancelledBy().getId()).isEqualTo(customer.getId());
        assertThat(booking.getCancellationReason()).isEqualTo("Khách đổi ý");
        assertThat(ticketsOf(bookingId)).allSatisfy(t -> {
            assertThat(t.getStatus()).isEqualTo(TicketStatus.CANCELLED);
        });

        // Seat A1 can be booked again immediately (no active ticket on it)
        String otherBooking = createBooking(false, seatA1);
        assertThat(reloadBooking(otherBooking).getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    @Test
    void case02_customerCancelsTwice_returns200IdempotentAndKeepsCancelledAt() throws Exception {
        String bookingId = createBooking(false, seatA1);
        MvcResult first = postCustomerCancel(bookingId, cancelBookingBody("\"Lần 1\""), true);
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        OffsetDateTime firstCancelledAt = reloadBooking(bookingId).getCancelledAt();

        MvcResult second = postCustomerCancel(bookingId, cancelBookingBody("\"Lần 2\""), true);

        assertThat(second.getResponse().getStatus()).isEqualTo(200);
        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledAt()).isEqualTo(firstCancelledAt);
        assertThat(booking.getCancellationReason()).isEqualTo("Lần 1");
        assertThat(ticketsOf(bookingId)).hasSize(1);
    }

    @Test
    void case03_customerCancelsConfirmedBookingNotCollected_returns200() throws Exception {
        String bookingId = createBooking(true, seatA1);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(countCollections(bookingId)).isZero();

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Đổi kế hoạch\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(ticketsOf(bookingId)).allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.CANCELLED));
        // Seat released
        assertThat(reloadBooking(createBooking(false, seatA1)).getStatus()).isEqualTo(BookingStatus.HOLDING);
        // Settlement so far: no collection exists
        assertThat(countCollections(bookingId)).isZero();
    }

    @Test
    void case04_customerCancelsCollectedBooking_returns409AndKeepsCollection() throws Exception {
        String bookingId = createBooking(true, seatA1);
        recordCollection(bookingId, 150_000L);
        Booking before = reloadBooking(bookingId);
        OffsetDateTime beforeCancelledAt = before.getCancelledAt();

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Tự hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        Booking after = reloadBooking(bookingId);
        assertThat(after.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(after.getCancelledAt()).isEqualTo(beforeCancelledAt);
        assertThat(ticketsOf(bookingId)).allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.CONFIRMED));
        assertThat(countCollections(bookingId)).isEqualTo(1L);
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("message").asString()).contains("đã thu tiền");
    }

    @Test
    void case05_adminCancelsCollectedBooking_returns200KeepsCollectionAndRevenueSeesIt() throws Exception {
        String bookingId = createBooking(true, seatA1);
        recordCollection(bookingId, 150_000L);

        // Customer is blocked, admin is allowed to cancel before departure
        MvcResult customerAttempt = postCustomerCancel(bookingId, cancelBookingBody("\"Tự hủy\""), true);
        assertThat(customerAttempt.getResponse().getStatus()).isEqualTo(409);

        MvcResult adminRes = postAdminCancel(bookingId, cancelBookingBody("\"Nhà xe hoàn tiền thủ công\""));
        assertThat(adminRes.getResponse().getStatus()).isEqualTo(200);

        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledBy().getId()).isEqualTo(admin.getId());
        assertThat(booking.getCancellationReason()).isEqualTo("Nhà xe hoàn tiền thủ công");
        assertThat(ticketsOf(bookingId)).allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.CANCELLED));
        assertThat(countCollections(bookingId)).isEqualTo(1L);

        // The collected amount is still reported as real revenue for the trip departure date (BR-26)
        String date = trip.getDepartureAt().atZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate().toString();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/bus-companies/" + company.getId() + "/reports/revenue/overview")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", date)
                        .param("to", date))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.report.analytics.collectedRevenue").value(150000))
                .andExpect(jsonPath("$.wsResponse.report.analytics.collectedTickets").value(1))
                .andExpect(jsonPath("$.wsResponse.report.analytics.cancelledCollectedRevenue").value(150000))
                .andExpect(jsonPath("$.wsResponse.report.analytics.cancelledCollectedTickets").value(1));
    }

    @Test
    void case06_cancelBookingWhenTripCompleted_returns409() throws Exception {
        String bookingId = createBooking(true, seatA1);
        trip.setStatus(TripStatus.COMPLETED);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).minusHours(3));
        trip.setActualArrivalAt(OffsetDateTime.now(ZoneOffset.UTC).minusHours(1));
        tripRepository.saveAndFlush(trip);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(ticketsOf(bookingId)).allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.CONFIRMED));
    }

    @Test
    void case07_cancelBookingWithPassengerPickedUp_returns409() throws Exception {
        String bookingId = createBooking(true, seatA1);
        markPassengerStatus(bookingId, PassengerTripStatus.PICKED_UP);
        OffsetDateTime beforeCancelledAt = reloadBooking(bookingId).getCancelledAt();

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("message").asString()).contains("lên xe");
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(reloadBooking(bookingId).getCancelledAt()).isEqualTo(beforeCancelledAt);
        assertThat(ticketsOf(bookingId)).allSatisfy(t -> {
            assertThat(t.getPassengerTripStatus()).isEqualTo(PassengerTripStatus.PICKED_UP);
            assertThat(t.getStatus()).isEqualTo(TicketStatus.CONFIRMED);
        });
    }

    @Test
    void case08_cancelBookingExpired_returns409() throws Exception {
        String bookingId = createBooking(false, seatA1);
        Booking booking = reloadBooking(bookingId);
        booking.setStatus(BookingStatus.EXPIRED);
        bookingRepository.saveAndFlush(booking);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("message").asString()).contains("hết hạn");
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.EXPIRED);
    }

    @Test
    void case09_customerReason501Chars_returns400Not409AndKeepsBooking() throws Exception {
        String bookingId = createBooking(true, seatA1);
        String reason = "x".repeat(501);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"" + reason + "\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("code").asInt()).isEqualTo(4);
        assertThat(root.path("message").asString()).contains("500");
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(reloadBooking(bookingId).getCancelledAt()).isNull();
    }

    @Test
    void case10_customerReason500Chars_returns200() throws Exception {
        String bookingId = createBooking(true, seatA1);
        String reason = "a".repeat(500);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"" + reason + "\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancellationReason()).isEqualTo(reason);
    }

    @Test
    void case11_customerReasonNull_returns200WithDefaultReason() throws Exception {
        String bookingId = createBooking(true, seatA1);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody(null), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancellationReason()).isEqualTo("Khách hàng tự hủy");
    }

    @Test
    void extra_customerCancelsWithoutBody_returns200WithDefaultReason() throws Exception {
        String bookingId = createBooking(false, seatA2);

        MvcResult res = postCustomerCancel(bookingId, "", false);

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancellationReason()).isEqualTo("Khách hàng tự hủy");
    }

    @Test
    void serviceLevel_cancelRulesReturnConflictSemantics() {
        String bookingId = createBooking(true, seatA1);
        recordCollection(bookingId, 150_000L);

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        bookingService.cancelCustomerBooking(customer, java.util.UUID.fromString(bookingId), new CancelBookingRequest()))
                .isInstanceOf(ApplicationException.class)
                .satisfies(ex -> assertThat(((ApplicationException) ex).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));

        BookingResponse adminCancelled = bookingService.cancelCompanyBooking(
                company.getId(), java.util.UUID.fromString(bookingId), adminCancelRequest("Hoàn tiền tại quầy"), admin);
        assertThat(adminCancelled.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(countCollections(bookingId)).isEqualTo(1L);
    }
}
