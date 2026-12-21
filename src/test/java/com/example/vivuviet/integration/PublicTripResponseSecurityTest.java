package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;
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
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BE-P08 — phần bảo mật API công khai (BUG-08, F-08, F-22, TC-SEC-05).
 * PublicTripResponse (GET /trips, GET /trips/{id}) không được có driverWage hay assignedBy/cancelledBy;
 * TripResponse admin (GET /bus-companies/{id}/trips/{tripId}) vẫn có driverWage để admin vận hành.
 */
class PublicTripResponseSecurityTest extends AbstractAnhApiIntegrationTest {

    @Test
    void publicSearch_hasNoDriverWageInAnyItem() throws Exception {
        publishedTrip.setDriverWage(777_000L);
        tripRepository.saveAndFlush(publishedTrip);
        UserAccount customer = saveUser("Khách signed P08");
        // An active booking with cancelledBy set must not leak internal actor UUIDs either
        Booking booking = saveBookingEntity(publishedTrip, customer, BookingStatus.CANCELLED);
        booking.setCancelledBy(admin);
        bookingRepository.saveAndFlush(booking);

        JsonNode root = getPublicJson("/trips?originAreaId=" + route.getOriginArea().getId()
                + "&destinationAreaId=" + route.getDestinationArea().getId()
                + "&departureDate=" + publishedTrip.getDepartureAt()
                .atZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate());
        JsonNode items = root.path("wsResponse");
        assertThat(items.isArray()).isTrue();
        assertThat(items.size()).isGreaterThanOrEqualTo(1);

        JsonNode mine = findTrip(items, publishedTrip.getId().toString());
        assertThat(mine).isNotNull();
        assertThat(mine.has("driverWage")).isFalse();
        assertThat(collectAllKeys(mine)).doesNotContain("driverWage");
        assertThat(mine.path("baseFareAmount").asLong()).isEqualTo(150_000L);
    }

    @Test
    void publicDetail_hasNoDriverWageOrInternalActorIdsIncludingSeats() throws Exception {
        publishedTrip.setDriverWage(777_000L);
        tripRepository.saveAndFlush(publishedTrip);

        JsonNode detail = getPublicJson("/trips/" + publishedTrip.getId() + "?includeSeats=true").path("wsResponse");

        assertThat(detail.path("id").asText()).isEqualTo(publishedTrip.getId().toString());
        assertThat(detail.has("driverWage")).isFalse();
        assertThat(collectAllKeys(detail)).doesNotContain("driverWage", "assignedBy", "cancelledBy", "collectedBy");
        assertThat(detail.path("seats").size()).isEqualTo(4);
        assertThat(detail.path("seats").get(0).path("seatCode").asText()).isEqualTo("A1");
        assertThat(detail.path("availableSeats").asInt()).isEqualTo(4);
    }

    @Test
    void publicSearch_neverExposesAssignmentAssignedByOrDriverPhone() throws Exception {
        BookedResult booked = bookConfirmed("A1");
        JsonNode detail = getPublicJson("/trips/" + publishedTrip.getId()).path("wsResponse");

        Set<String> keys = collectAllKeys(detail);
        assertThat(keys).doesNotContain("driverWage", "assignedBy", "assignedByName", "driverPhone", "cancelledBy");
        assertThat(keys).doesNotContain("collectedBy");
        // assignment summary (if present) carries no internal actor UUID or driver phone on the public API
        if (detail.has("assignment") && !detail.path("assignment").isNull()) {
            assertThat(detail.path("assignment").has("assignedBy")).isFalse();
            assertThat(detail.path("assignment").has("assignedByName")).isFalse();
            assertThat(detail.path("assignment").has("driverPhone")).isFalse();
        }
        assertThat(detail.path("availableSeats").asInt()).isEqualTo(3);
        assertThat(booked.bookingId).isNotBlank();
    }

    @Test
    void adminTripDetail_keepsDriverWageAndAssignment() throws Exception {
        JsonNode root = getJson("/bus-companies/" + company.getId() + "/trips/" + publishedTrip.getId(), adminToken);
        JsonNode tripNode = root.path("wsResponse").path("trip");
        assertThat(tripNode.path("driverWage").asLong()).isEqualTo(350_000L);
        assertThat(tripNode.path("assignment").path("assignedBy").asText()).isEqualTo(admin.getId().toString());
        assertThat(tripNode.path("assignment").path("plateNumber").asText()).isEqualTo(vehicle.getPlateNormalized());
    }

    @Test
    void adminTripList_keepsDriverWage() throws Exception {
        JsonNode root = getJson("/bus-companies/" + company.getId() + "/trips", adminToken);
        JsonNode list = root.path("wsResponse");
        JsonNode mine = findTrip(list, publishedTrip.getId().toString());
        assertThat(mine).isNotNull();
        assertThat(mine.path("driverWage").asLong()).isEqualTo(350_000L);
    }

    @Test
    void tripResponseJson_publicMapperHasDriverWageNull_soNonNullSerializerOmitsKey() throws Exception {
        // Directly verify the service output: public DTO field is null (omitted via @JsonInclude(NON_NULL))
        var tripServiceDetail = tripService.getPublicTrip(publishedTrip.getId(), false);
        assertThat(tripServiceDetail.getDriverWage()).isNull();
        var adminDetail = tripService.getCompanyTripDetail(company.getId(), publishedTrip.getId());
        assertThat(adminDetail.getTrip().getDriverWage()).isEqualTo(350_000L);

        // Serialized DTO (same serializer as HTTP) has no driverWage key
        String json = objectMapper.writeValueAsString(tripServiceDetail);
        JsonNode node = objectMapper.readTree(json);
        assertThat(node.has("driverWage")).isFalse();
    }

    @Test
    void publicDetail_forDraftOrCancelledTrip_returns404() throws Exception {
        Trip draft = newTrip("DRAFT-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(4),
                TripStatus.DRAFT, TripSalesStatus.CLOSED);
        snapshotSeats(draft, "A1");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/trips/" + draft.getId()))
                .andExpect(status().isNotFound());

        publishedTrip.setStatus(TripStatus.CANCELLED);
        publishedTrip.setSalesStatus(TripSalesStatus.CLOSED);
        tripRepository.saveAndFlush(publishedTrip);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/trips/" + publishedTrip.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicTripDetail_containsNoDriverWageKeyEvenWhenDriverWageIsZero() throws Exception {
        publishedTrip.setDriverWage(0L);
        tripRepository.saveAndFlush(publishedTrip);

        String raw = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/trips/" + publishedTrip.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.tripCode").value(publishedTrip.getTripCode()))
                .andReturn().getResponse().getContentAsString();
        assertThat(raw).doesNotContain("driverWage");
        JsonNode root = objectMapper.readTree(raw);
        assertThat(root.path("wsResponse").has("driverWage")).isFalse();
    }

    private record BookedResult(String bookingId) {
    }

    private BookedResult bookConfirmed(String seatCode) {
        UserAccount customer = saveUser("Khách P08");
        Booking booking = saveBookingEntity(publishedTrip, customer, BookingStatus.CONFIRMED);
        TripSeat seat = seatOf(publishedTrip, seatCode);
        Ticket ticket = saveTicketEntity(booking, seat, TicketStatus.CONFIRMED, 150_000L);
        ticket.setPassengerTripStatus(PassengerTripStatus.WAITING_PICKUP);
        ticketRepository.saveAndFlush(ticket);
        return new BookedResult(booking.getId().toString());
    }

    private JsonNode findTrip(JsonNode array, String id) {
        if (array == null || !array.isArray()) return null;
        for (JsonNode item : array) {
            if (id.equals(item.path("id").asText())) return item;
        }
        return null;
    }

    private Set<String> collectAllKeys(JsonNode node) {
        Set<String> keys = new HashSet<>();
        collectKeys(node, keys);
        return keys;
    }
}
