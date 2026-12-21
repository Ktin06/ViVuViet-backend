package com.example.vivuviet.integration;

import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P07 — biên & nhánh bổ sung của hủy đơn (F-06, F-01, TC-CAN-02..07):
 * - lý do 501 ký tự cho Admin cũng là 400, không chạm DB;
 * - khách không được hủy đơn của người khác (404) và không lộ/thay collection;
 * - các chặn khi chuyến đã xuất bến, vé đã trả khách, đơn đã hủy lần 2 ở mức HTTP;
 * - booking 2 vé / 2 ghế: hủy mở cả 2 ghế, collection của 1 vé đã thu vẫn chặn khách.
 */
class BookingCancelEdgeIntegrationTests extends AbstractBookingCancelIntegrationTest {

    @Test
    void adminCancel_reason501_returns400AndKeepsBooking() throws Exception {
        String bookingId = createBooking(true, seatA1);

        MvcResult res = postAdminCancel(bookingId, cancelBookingBody("\"" + "z".repeat(501) + "\""));

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("code").asInt()).isEqualTo(4);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void adminCancel_blankReason_returns400() throws Exception {
        String bookingId = createBooking(true, seatA1);

        MvcResult res = postAdminCancel(bookingId, cancelBookingBody("\"   \""));

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancelBookingOfAnotherCustomer_returns404AndDoesNotChangeData() throws Exception {
        String bookingId = createBooking(true, seatA1);
        var other = saveUser("Khách khác P07");
        String otherToken = jwtService.generateAccessToken(other.getId(), java.util.List.of());

        MvcResult res = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/me/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(cancelBookingBody("\"Chiếm đơn\"")))
                .andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(404);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(reloadBooking(bookingId).getCancelledAt()).isNull();
    }

    @Test
    void cancelWhenTripInProgress_returns409() throws Exception {
        String bookingId = createBooking(true, seatA1);
        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        tripRepository.saveAndFlush(trip);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancelWhenActualDepartureSetOnScheduledTrip_returns409() throws Exception {
        String bookingId = createBooking(true, seatA1);
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripRepository.saveAndFlush(trip);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancelWhenPassengerDroppedOff_returns409() throws Exception {
        String bookingId = createBooking(true, seatA1);
        markPassengerStatus(bookingId, PassengerTripStatus.DROPPED_OFF);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void customerCancelAfterAdminCancel_isIdempotent200() throws Exception {
        String bookingId = createBooking(true, seatA1);
        assertThat(postAdminCancel(bookingId, cancelBookingBody("\"Nhà xe hủy\"")).getResponse().getStatus())
                .isEqualTo(200);
        OffsetDateTime cancelledAt = reloadBooking(bookingId).getCancelledAt();

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Tự hủy sau\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(reloadBooking(bookingId).getCancelledAt()).isEqualTo(cancelledAt);
    }

    @Test
    void multiTicketBooking_oneCollectedTicketStillBlocksCustomerCancel() throws Exception {
        String bookingId = createBooking(true, seatA1, seatA2);
        assertThat(ticketsOf(bookingId)).hasSize(2);
        var firstTicket = ticketsOf(bookingId).get(0);
        recordCollectionForTicket(firstTicket, 150_000L);

        MvcResult res = postCustomerCancel(bookingId, cancelBookingBody("\"Hủy cả đơn\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(409);
        Booking booking = reloadBooking(bookingId);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(countCollections(bookingId)).isEqualTo(1L);
    }

    @Test
    void multiTicketBooking_adminCancelMarksAllTicketsCancelledAndReleasesAllSeats() throws Exception {
        String bookingId = createBooking(true, seatA1, seatA2);

        MvcResult res = postAdminCancel(bookingId, cancelBookingBody("\"Chuyến đổi xe\""));

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(ticketsOf(bookingId)).hasSize(2)
                .allSatisfy(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.CANCELLED));
        assertThat(reloadBooking(createBooking(false, seatA1)).getStatus()).isEqualTo(BookingStatus.HOLDING);
        assertThat(reloadBooking(createBooking(false, seatA2)).getStatus()).isEqualTo(BookingStatus.HOLDING);
    }

    @Test
    void cancelNonExistentBooking_returns404() throws Exception {
        MvcResult res = postCustomerCancel(UUID.randomUUID().toString(), cancelBookingBody("\"Hủy\""), true);

        assertThat(res.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void serviceLevel_cancelBookingWhenTripHasActualDeparture_returnsConflict() {
        String bookingId = createBooking(true, seatA1);
        trip.setActualDepartureAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripRepository.saveAndFlush(trip);

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        bookingService.cancelCustomerBooking(
                                customer, UUID.fromString(bookingId), adminCancelRequest(null)))
                .isInstanceOf(com.example.vivuviet.exception.ApplicationException.class)
                .hasMessageContaining("xuất bến");
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }
}
