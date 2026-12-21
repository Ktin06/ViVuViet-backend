package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import com.example.vivuviet.util.Enums.DriverProfileStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P03 (F-12): kiểm chứng 5 trigger toàn vẹn trong V7 trên PostgreSQL thật,
 * mỗi trigger có ít nhất 1 ca vi phạm bị DB từ chối và 1 ca hợp lệ được chấp nhận.
 */
class PostgresTriggerIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void trgTicketsSameTrip_rejectsSeatFromAnotherTrip() {
        World world = world();
        TripSeat seatOfTripB = world.otherTripSeats().get(0);
        Booking bookingOfTripA = saveBooking(world.trip(), world.customer(), BookingStatus.HOLDING,
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));

        assertThatThrownBy(() -> saveTicket(bookingOfTripA, seatOfTripB, TicketStatus.HOLDING, 120_000L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("does not belong to booking trip");

        assertThat(saveTicket(bookingOfTripA, world.tripSeats().get(0), TicketStatus.HOLDING, 120_000L).getId()).isNotNull();
    }

    @Test
    void trgTripVehicleSameCompany_rejectsVehicleOfAnotherCompany() {
        World world = world();
        assertThatThrownBy(() -> assignVehicle(world.trip(), world.foreignVehicle(), world.admin()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("does not belong to trip company");
    }

    @Test
    void trgTripDriverSameCompany_rejectsDriverOfAnotherCompany() {
        World world = world();
        assertThatThrownBy(() -> assignDriver(world.otherTrip(), world.driver(), world.admin()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("does not belong to trip company");
    }

    @Test
    void trgTripsCompanyUniqueCode_rejectsDuplicateTripCodeIgnoringCase() {
        World world = world();
        assertThatThrownBy(() -> saveTrip(world.route(), world.trip().getTripCode().toLowerCase(),
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(3), TripStatus.DRAFT, TripSalesStatus.CLOSED))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("already exists for company");
    }

    @Test
    void trgDriverProfilesSingleCompany_requiresDriverRoleAndSingleProfile() {
        World world = world();
        UserAccount plainMemberUser = saveUser("Thành viên thường");
        CompanyMember member = new CompanyMember();
        member.setCompany(world.company());
        member.setUser(plainMemberUser);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member = companyMemberRepository.saveAndFlush(member);

        CompanyMember finalMember = member;
        String raises = "must have DRIVER role before creating driver profile";
        assertThatThrownBy(() -> {
            DriverProfile profile = new DriverProfile();
            profile.setMembership(finalMember);
            profile.setLicenseNumber("GPLX-PG-" + uniqueSuffix());
            profile.setLicenseClass("D2");
            profile.setLicenseExpiresOn(java.time.LocalDate.now().plusYears(2));
            profile.setStatus(DriverProfileStatus.ACTIVE);
            driverProfileRepository.saveAndFlush(profile);
        })
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(raises);
    }

    @Test
    void trgDriverProfilesSingleCompany_rejectsSecondProfileForSameUserInOtherCompany() {
        World world = world();
        BusCompany secondCompany = saveCompany("Công ty thứ hai");
        CompanyMember membership = new CompanyMember();
        membership.setCompany(secondCompany);
        membership.setUser(world.driverUser());
        membership.setStatus(CompanyMemberStatus.ACTIVE);
        membership = companyMemberRepository.saveAndFlush(membership);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(membership, CompanyMemberRoleType.DRIVER));

        CompanyMember finalMembership = membership;
        String raises = "already has a driver profile in another bus company";
        assertThatThrownBy(() -> {
            DriverProfile profile = new DriverProfile();
            profile.setMembership(finalMembership);
            profile.setLicenseNumber("GPLX-PG2-" + uniqueSuffix());
            profile.setLicenseClass("D2");
            profile.setLicenseExpiresOn(java.time.LocalDate.now().plusYears(2));
            profile.setStatus(DriverProfileStatus.ACTIVE);
            driverProfileRepository.saveAndFlush(profile);
        })
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(raises);
    }

    @Test
    void allFiveV7TriggersAreInstalledOnPostgres() {
        List<String> names = jdbcTemplate.queryForList(
                "select trigger_name from information_schema.triggers where trigger_schema = 'public' order by trigger_name",
                String.class);
        assertThat(names).contains(
                "trg_tickets_same_trip",
                "trg_trip_vehicle_same_company",
                "trg_trip_driver_same_company",
                "trg_trips_company_unique_code",
                "trg_driver_profiles_single_company");
    }

    private World world() {
        BusCompany company = saveCompany("Trigger Bus");
        UserAccount admin = addMember(company, CompanyMemberRoleType.COMPANY_ADMIN);
        UserAccount driverUser = addMember(company, CompanyMemberRoleType.DRIVER);
        DriverProfile driver = saveDriverProfile(driverUser, company);
        Area origin = saveArea("Huế");
        Area destination = saveArea("Đà Nẵng");
        Route route = saveRoute(company, origin, destination);
        Vehicle vehicle = saveVehicle(company, 2, "B1", "B2");
        Trip trip = saveTrip(route, "TG-" + uniqueSuffix(), OffsetDateTime.now(ZoneOffset.UTC).plusDays(1),
                TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(trip, vehicle, admin);
        assignDriver(trip, driver, admin);
        List<TripSeat> seats = snapshotSeats(trip, vehicle, "B1", "B2");

        BusCompany otherCompany = saveCompany("Other Trigger Bus");
        UserAccount otherAdmin = addMember(otherCompany, CompanyMemberRoleType.COMPANY_ADMIN);
        UserAccount otherDriverUser = addMember(otherCompany, CompanyMemberRoleType.DRIVER);
        DriverProfile otherDriver = saveDriverProfile(otherDriverUser, otherCompany);
        Area otherOrigin = saveArea("Vinh");
        Area otherDestination = saveArea("Hà Tĩnh");
        Route otherRoute = saveRoute(otherCompany, otherOrigin, otherDestination);
        Vehicle otherVehicle = saveVehicle(otherCompany, 1, "C1");
        Trip otherTrip = saveTrip(otherRoute, "TGO-" + uniqueSuffix(),
                OffsetDateTime.now(ZoneOffset.UTC).plusDays(2), TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicle(otherTrip, otherVehicle, otherAdmin);
        assignDriver(otherTrip, otherDriver, otherAdmin);
        List<TripSeat> otherSeats = snapshotSeats(otherTrip, otherVehicle, "C1");

        return new World(company, admin, driverUser, driver, route, vehicle, trip, seats,
                otherCompany, otherDriver, otherTrip, otherSeats, otherVehicle, saveUser("Khách Trigger"));
    }

    private record World(BusCompany company, UserAccount admin, UserAccount driverUser, DriverProfile driver,
                         Route route, Vehicle vehicle, Trip trip, List<TripSeat> tripSeats,
                         BusCompany otherCompany, DriverProfile otherDriver, Trip otherTrip,
                         List<TripSeat> otherTripSeats, Vehicle foreignVehicle, UserAccount customer) {
    }
}
