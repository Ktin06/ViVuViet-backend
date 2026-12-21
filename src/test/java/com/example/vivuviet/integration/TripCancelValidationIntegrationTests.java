package com.example.vivuviet.integration;

import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P07 — validate hủy chuyến phía Admin (F-06, TC-CAN-05/06, TC-VAL-06).
 * Case 12–14 trong 06-ke-hoach-test.md §3.7: thiếu body / {} / reason rỗng / 501 ký tự → 400 và chuyến vẫn SCHEDULED + OPEN;
 * reason 500 ký tự → 200 và chuyến CANCELLED + CLOSED.
 */
class TripCancelValidationIntegrationTests extends AbstractBookingCancelIntegrationTest {

    @Test
    void case12_cancelTripWithoutBody_returns400AndKeepsTripOpen() throws Exception {
        MvcResult res = performTripCancel("", false);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        assertThat(readCode(res)).isEqualTo(4);
        confirmTripStillOpen();
    }

    @Test
    void case13_cancelTripWithEmptyObject_returns400() throws Exception {
        MvcResult res = performTripCancel("{\"wsRequest\":{}}", true);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        confirmTripStillOpen();
    }

    @Test
    void case13b_cancelTripWithBlankReason_returns400() throws Exception {
        MvcResult res = performTripCancel("{\"wsRequest\":{\"reason\":\"   \"}}", true);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("message").asString()).contains("Lý do hủy");
        confirmTripStillOpen();
    }

    @Test
    void case13c_cancelTripWithReason501Chars_returns400() throws Exception {
        MvcResult res = performTripCancel("{\"wsRequest\":{\"reason\":\"" + "y".repeat(501) + "\"}}", true);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        confirmTripStillOpen();
    }

    @Test
    void case13d_cancelTripWithNullBodyLiteral_returns400() throws Exception {
        MvcResult res = performTripCancel("null", true);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        confirmTripStillOpen();
    }

    @Test
    void case14_cancelTripWithReason500Chars_returns200AndCancelsTrip() throws Exception {
        String reason = "b".repeat(500);
        String bookingId = createBooking(true, seatA1);

        MvcResult res = performTripCancel("{\"wsRequest\":{\"reason\":\"" + reason + "\"}}", true);

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        Trip cancelled = tripRepository.findById(trip.getId()).orElseThrow();
        assertThat(cancelled.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(cancelled.getSalesStatus()).isEqualTo(TripSalesStatus.CLOSED);
        assertThat(cancelled.getCancelledAt()).isNotNull();
        assertThat(cancelled.getCancellationReason()).isEqualTo(reason);

        // Existing booking of the cancelled trip is moved to CANCELLED as well
        assertThat(reloadBooking(bookingId).getStatus()).isEqualTo(com.example.vivuviet.util.Enums.BookingStatus.CANCELLED);
    }

    @Test
    void cancelTripWithInvalidDescription2001Chars_returns400() throws Exception {
        String body = "{\"wsRequest\":{\"reason\":\"Sự cố xe\",\"description\":\"" + "d".repeat(2001) + "\"}}";

        MvcResult res = performTripCancel(body, true);

        assertThat(res.getResponse().getStatus()).isEqualTo(400);
        confirmTripStillOpen();
    }

    @Test
    void cancelTripWithoutAdminRole_returns403() throws Exception {
        MvcResult res = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/bus-companies/" + company.getId() + "/trips/" + trip.getId() + "/cancel")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"reason\":\"Khách không có quyền\"}}"))
                .andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(403);
        confirmTripStillOpen();
    }

    @Test
    void cancelTripAlreadyCancelled_isIdempotent200() throws Exception {
        assertThat(performTripCancel("{\"wsRequest\":{\"reason\":\"Lần 1\"}}", true).getResponse().getStatus())
                .isEqualTo(200);
        Trip afterFirst = tripRepository.findById(trip.getId()).orElseThrow();
        var firstReason = afterFirst.getCancellationReason();

        MvcResult second = performTripCancel("{\"wsRequest\":{\"reason\":\"Lần 2\"}}", true);

        assertThat(second.getResponse().getStatus()).isEqualTo(200);
        Trip afterSecond = tripRepository.findById(trip.getId()).orElseThrow();
        assertThat(afterSecond.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(afterSecond.getCancellationReason()).isEqualTo(firstReason);
    }

    @Test
    void cancelTripDraft_validReason_returns200AndCancels() throws Exception {
        Trip draft = new Trip();
        draft.setRoute(route);
        draft.setTripCode("P07D-" + unique);
        draft.setFareAmount(150_000L);
        draft.setCurrency("VND");
        draft.setDepartureAt(trip.getDepartureAt().plusDays(1));
        draft.setExpectedArrivalAt(trip.getExpectedArrivalAt().plusDays(1));
        draft.setBookingCutoffAt(trip.getBookingCutoffAt().plusDays(1));
        draft.setDriverWage(0L);
        draft.setStatus(TripStatus.DRAFT);
        draft.setSalesStatus(TripSalesStatus.CLOSED);
        draft = tripRepository.saveAndFlush(draft);

        MvcResult res = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/bus-companies/" + company.getId() + "/trips/" + draft.getId() + "/cancel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"reason\":\"Không khai thác chuyến nháp\"}}"))
                .andReturn();

        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(tripRepository.findById(draft.getId()).orElseThrow().getStatus()).isEqualTo(TripStatus.CANCELLED);
    }

    private int readCode(MvcResult res) throws Exception {
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("code").asInt();
    }
}
