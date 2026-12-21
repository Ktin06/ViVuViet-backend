package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.driver.UpdateTripStatusRequest;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.*;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.service.driver.DriverService;
import com.example.vivuviet.util.Enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P05 (BUG-02, AC-10.1.3, BR-15): xuất bến sớm quá ngưỡng 60', actualAt
 * tương lai > now+1', hoàn thành khi actualArrival < actualDeparture.
 */
class TripDepartureRulesIntegrationTests extends AbstractTripIntegrationTest {

    @Autowired private DriverService driverService;

    private BusCompany company;
    private UserAccount admin;
    private Route route;
    private Vehicle vehicle;
    private DriverProfile driver;
    private UserAccount driverUser;

    @BeforeEach
    void setUp() {
        company = saveCompany();
        admin = saveUser("Admin P05B");
        addMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);
        route = saveRoute(company);
        vehicle = saveVehicle(company, 2);
        driver = saveDriver(company);
        driverUser = driver.getMembership().getUser();
    }

    @Test
    void departMoreThanSixtyMinutesEarly_returnsConflictAndStaysScheduled() {
        Trip trip = readyTrip(OffsetDateTime.now(ZoneOffset.UTC).plusHours(3));

        assertThatThrownBy(() -> driverService.updateTripStatus(driverUser, trip.getId(),
                status(TripStatus.IN_PROGRESS, null)))
                .isInstanceOf(ApplicationException.class)
                .satisfies(ex -> assertThat(((ApplicationException) ex).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        Trip reloaded = tripRepository.findById(trip.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TripStatus.SCHEDULED);
        assertThat(reloaded.getActualDepartureAt()).isNull();
    }

    @Test
    void departWithinSixtyMinuteWindow_succeedsAndRecordsActualDeparture() {
        Trip trip = readyTrip(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(45));

        driverService.updateTripStatus(driverUser, trip.getId(), status(TripStatus.IN_PROGRESS, null));

        Trip reloaded = tripRepository.findById(trip.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(reloaded.getSalesStatus()).isEqualTo(TripSalesStatus.CLOSED);
        assertThat(reloaded.getActualDepartureAt()).isNotNull();
    }

    @Test
    void actualAtMoreThanOneMinuteInFuture_returnsBadRequest() {
        Trip trip = readyTrip(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(45));

        assertThatThrownBy(() -> driverService.updateTripStatus(driverUser, trip.getId(),
                status(TripStatus.IN_PROGRESS, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5))))
                .isInstanceOf(ApplicationException.class)
                .satisfies(ex -> assertThat(((ApplicationException) ex).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(tripRepository.findById(trip.getId()).orElseThrow().getStatus()).isEqualTo(TripStatus.SCHEDULED);
    }

    @Test
    void completeBeforeActualDeparture_returnsConflictAndStaysInProgress() {
        Trip trip = readyTrip(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(20));
        driverService.updateTripStatus(driverUser, trip.getId(), status(TripStatus.IN_PROGRESS, null));
        OffsetDateTime actualDeparture = tripRepository.findById(trip.getId()).orElseThrow().getActualDepartureAt();

        assertThatThrownBy(() -> driverService.updateTripStatus(driverUser, trip.getId(),
                status(TripStatus.COMPLETED, actualDeparture.minusMinutes(5))))
                .isInstanceOf(ApplicationException.class)
                .satisfies(ex -> assertThat(((ApplicationException) ex).getHttpStatus()).isIn(HttpStatus.CONFLICT, HttpStatus.BAD_REQUEST));
        Trip reloaded = tripRepository.findById(trip.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(reloaded.getActualArrivalAt()).isNull();
    }

    @Test
    void departBeforeDriverAcceptsAssignment_returnsConflict() {
        Trip trip = saveTrip(route, "DP5-" + unique(), OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(30),
                TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicleRaw(trip, vehicle, admin);
        assignDriverRaw(trip, driver, admin);

        assertThatThrownBy(() -> driverService.updateTripStatus(driverUser, trip.getId(),
                status(TripStatus.IN_PROGRESS, null)))
                .isInstanceOf(ApplicationException.class)
                .satisfies(ex -> assertThat(((ApplicationException) ex).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    private Trip readyTrip(OffsetDateTime departureAt) {
        Trip trip = saveTrip(route, "DP-" + unique(), departureAt, TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicleRaw(trip, vehicle, admin);
        assignDriverRaw(trip, driver, admin);
        driverService.acceptTrip(driverUser, trip.getId());
        return trip;
    }

    private UpdateTripStatusRequest status(TripStatus status, OffsetDateTime actualAt) {
        UpdateTripStatusRequest request = new UpdateTripStatusRequest();
        request.setStatus(status);
        request.setActualAt(actualAt);
        return request;
    }
}
