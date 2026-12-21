package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.trip.AssignTripRequest;
import com.example.vivuviet.dto.request.trip.UpdateTripRequest;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.*;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.trip.TripService;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P05 (BUG-02, AC-14.1.2): chặn trùng lịch xe/tài xế ở assign, update giờ
 * và publish; 2 DRAFT trùng giờ assign được nhưng chỉ 1 publish thành công.
 */
class TripAssignmentOverlapIntegrationTests extends AbstractTripIntegrationTest {

    @Autowired private TripService tripService;

    private BusCompany company;
    private UserAccount admin;
    private Route route;
    private Vehicle vehicleA;
    private Vehicle vehicleB;
    private DriverProfile driverA;
    private DriverProfile driverB;
    private UserAccount driverUserA;
    private UserAccount driverUserB;

    @BeforeEach
    void setUp() {
        company = saveCompany();
        admin = saveUser("Admin P05");
        addMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);
        route = saveRoute(company);
        vehicleA = saveVehicle(company, 2);
        vehicleB = saveVehicle(company, 2);
        driverA = saveDriver(company);
        driverB = saveDriver(company);
        driverUserA = driverA.getMembership().getUser();
        driverUserB = driverB.getMembership().getUser();
    }

    @Test
    void assignSameVehicleOverlappingScheduledTrip_returnsConflict() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
        Trip scheduled = scheduledWithVehicleAndDriver(base);
        Trip draft = saveTrip(route, "OV2-" + unique(), base.plusMinutes(30), TripStatus.DRAFT, TripSalesStatus.CLOSED);

        assertThatThrownBy(() -> tripService.assignTrip(company.getId(), draft.getId(),
                assignRequest(vehicleA, driverUserB), admin))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Xe đang bị trùng lịch");
    }

    @Test
    void assignSameDriverOverlappingScheduledTrip_returnsConflict() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
        scheduledWithVehicleAndDriver(base);
        Trip draft = saveTrip(route, "OV4-" + unique(), base.plusMinutes(45), TripStatus.DRAFT, TripSalesStatus.CLOSED);

        assertThatThrownBy(() -> tripService.assignTrip(company.getId(), draft.getId(),
                assignRequest(vehicleB, driverUserA), admin))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Tài xế đang bị trùng lịch");
    }

    @Test
    void assignVehicleAndDriverAdjacentNonOverlappingWindows_succeeds() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(4);
        scheduledWithVehicleAndDriver(base);
        Trip next = saveTrip(route, "OV6-" + unique(), base.plusHours(2), TripStatus.DRAFT, TripSalesStatus.CLOSED);

        var summary = tripService.assignTrip(company.getId(), next.getId(),
                assignRequest(vehicleA, driverUserA), admin);

        assertThat(summary.getPlateNumber()).isEqualTo(vehicleA.getPlateNormalized());
    }

    @Test
    void twoDraftsSameWindowCanBothBeAssigned_thenOnlyOnePublishes() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(5);
        Trip draft1 = saveTrip(route, "OV7-" + unique(), base, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        Trip draft2 = saveTrip(route, "OV8-" + unique(), base.plusMinutes(20), TripStatus.DRAFT, TripSalesStatus.CLOSED);
        tripService.assignTrip(company.getId(), draft1.getId(), assignRequest(vehicleA, driverUserA), admin);
        tripService.assignTrip(company.getId(), draft2.getId(), assignRequest(vehicleA, driverUserA), admin);

        assertThat(tripService.publishTrip(company.getId(), draft1.getId(), admin).getStatus())
                .isEqualTo(TripStatus.SCHEDULED);
        assertThatThrownBy(() -> tripService.publishTrip(company.getId(), draft2.getId(), admin))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("trùng lịch");
        Trip reloaded = tripRepository.findById(draft2.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TripStatus.DRAFT);
        assertThat(reloaded.getSalesStatus()).isEqualTo(TripSalesStatus.CLOSED);
    }

    @Test
    void updateDraftScheduleIntoOverlap_returnsConflictAndKeepsOldTimes() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS).plusDays(6);
        scheduledWithVehicleAndDriver(base);
        OffsetDateTime draftDeparture = base.plusDays(1);
        Trip draft = saveTrip(route, "OVA-" + unique(), draftDeparture, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        tripService.assignTrip(company.getId(), draft.getId(), assignRequest(vehicleA, driverUserA), admin);

        assertThatThrownBy(() -> tripService.updateTrip(company.getId(), draft.getId(), updateRequest(base)))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("trùng lịch");
        assertThat(tripRepository.findById(draft.getId()).orElseThrow().getDepartureAt()).isEqualTo(draftDeparture);
    }

    @Test
    void updateDraftScheduleToFreeSlot_thenPublishSucceeds() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS).plusDays(7);
        scheduledWithVehicleAndDriver(base);
        Trip draft = saveTrip(route, "OVC-" + unique(), base.plusDays(1), TripStatus.DRAFT, TripSalesStatus.CLOSED);
        tripService.assignTrip(company.getId(), draft.getId(), assignRequest(vehicleA, driverUserA), admin);

        OffsetDateTime freeDeparture = base.plusDays(1).plusHours(3);
        var updated = tripService.updateTrip(company.getId(), draft.getId(), updateRequest(freeDeparture));
        assertThat(updated.getDepartureAt()).isEqualTo(freeDeparture);
        var published = tripService.publishTrip(company.getId(), draft.getId(), admin);
        assertThat(published.getStatus()).isEqualTo(TripStatus.SCHEDULED);
        assertThat(published.getSalesStatus()).isEqualTo(TripSalesStatus.OPEN);
    }

    @Test
    void cancelledOrCompletedTripsDoNotBlockNewAssignment() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(8);
        Trip completed = saveTrip(route, "OVD-" + unique(), base, TripStatus.COMPLETED, TripSalesStatus.CLOSED);
        assignVehicleRaw(completed, vehicleA, admin);
        assignDriverRaw(completed, driverA, admin);
        Trip cancelled = saveTrip(route, "OVE-" + unique(), base.plusMinutes(10), TripStatus.CANCELLED, TripSalesStatus.CLOSED);
        cancelled.setCancelledAt(OffsetDateTime.now(ZoneOffset.UTC));
        cancelled.setCancellationReason("Test");
        tripRepository.saveAndFlush(cancelled);
        Trip draft = saveTrip(route, "OVF-" + unique(), base.plusMinutes(20), TripStatus.DRAFT, TripSalesStatus.CLOSED);

        assertThat(tripService.assignTrip(company.getId(), draft.getId(),
                assignRequest(vehicleA, driverUserA), admin)).isNotNull();
    }

    @Test
    void assignReplacesPreviousAssignmentAndKeepsOnlyOneActive() {
        var base = OffsetDateTime.now(ZoneOffset.UTC).plusDays(9);
        Trip draft = saveTrip(route, "OVG-" + unique(), base, TripStatus.DRAFT, TripSalesStatus.CLOSED);
        tripService.assignTrip(company.getId(), draft.getId(), assignRequest(vehicleA, driverUserA), admin);
        tripService.assignTrip(company.getId(), draft.getId(), assignRequest(vehicleB, driverUserB), admin);

        assertThat(vehicleAssignmentRepository.findAllActiveByTripIds(List.of(draft.getId()))).hasSize(1);
        assertThat(vehicleAssignmentRepository.findActiveByTripId(draft.getId()).orElseThrow().getVehicle().getId())
                .isEqualTo(vehicleB.getId());
        assertThat(driverAssignmentRepository.findActiveByTripIdAndDutyRole(draft.getId(), DriverDutyRole.PRIMARY)
                .orElseThrow().getDriverProfile().getId()).isEqualTo(driverB.getId());
    }

    @Test
    void assignDriverSuspended_returnsConflict() {
        Trip draft = saveTrip(route, "OVH-" + unique(), OffsetDateTime.now(ZoneOffset.UTC).plusDays(10),
                TripStatus.DRAFT, TripSalesStatus.CLOSED);
        driverA.setStatus(DriverProfileStatus.SUSPENDED);
        driverProfileRepository.saveAndFlush(driverA);

        assertThatThrownBy(() -> tripService.assignTrip(company.getId(), draft.getId(),
                assignRequest(vehicleA, driverUserA), admin))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("bị khóa");
    }

    private Trip scheduledWithVehicleAndDriver(OffsetDateTime base) {
        Trip scheduled = saveTrip(route, "OV1-" + unique(), base, TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicleRaw(scheduled, vehicleA, admin);
        assignDriverRaw(scheduled, driverA, admin);
        return scheduled;
    }

    private UpdateTripRequest updateRequest(OffsetDateTime departureAt) {
        UpdateTripRequest request = new UpdateTripRequest();
        request.setDepartureAt(departureAt);
        request.setExpectedArrivalAt(departureAt.plusHours(2));
        request.setBookingCutoffAt(departureAt.minusMinutes(30));
        return request;
    }

    private AssignTripRequest assignRequest(Vehicle vehicle, UserAccount driver) {
        AssignTripRequest request = new AssignTripRequest();
        request.setVehicleId(vehicle.getId());
        request.setDriverId(driver.getId());
        return request;
    }
}
