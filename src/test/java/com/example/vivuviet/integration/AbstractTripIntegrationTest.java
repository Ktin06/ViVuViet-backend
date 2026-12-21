package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.*;
import com.example.vivuviet.entity.route.*;
import com.example.vivuviet.entity.trip.*;
import com.example.vivuviet.entity.vehicle.*;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.*;
import com.example.vivuviet.repository.route.*;
import com.example.vivuviet.repository.trip.*;
import com.example.vivuviet.repository.vehicle.*;
import com.example.vivuviet.util.Enums.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@SpringBootTest
@ActiveProfiles("test")
abstract class AbstractTripIntegrationTest {

    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected UserRepository userRepository;
    @Autowired protected BusCompanyRepository busCompanyRepository;
    @Autowired protected CompanyMemberRepository companyMemberRepository;
    @Autowired protected CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired protected DriverProfileRepository driverProfileRepository;
    @Autowired protected AreaRepository areaRepository;
    @Autowired protected RouteRepository routeRepository;
    @Autowired protected VehicleRepository vehicleRepository;
    @Autowired protected SeatLayoutRepository seatLayoutRepository;
    @Autowired protected SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Autowired protected TripRepository tripRepository;
    @Autowired protected TripVehicleAssignmentRepository vehicleAssignmentRepository;
    @Autowired protected TripDriverAssignmentRepository driverAssignmentRepository;

    protected String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected UserAccount saveUser(String name) {
        UserAccount user = new UserAccount();
        user.setFullName(name);
        user.setEmail("p05-" + unique() + "@a.test");
        user.setPhone("097" + UUID.randomUUID().toString().replaceAll("[^0-9]", "2").substring(0, 7));
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    protected BusCompany saveCompany() {
        String u = unique();
        BusCompany company = new BusCompany();
        company.setName("P05 Bus " + u);
        company.setSlug("p05-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        return busCompanyRepository.saveAndFlush(company);
    }

    protected CompanyMember addMember(BusCompany company, UserAccount user, CompanyMemberRoleType role) {
        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setJoinedAt(OffsetDateTime.now(ZoneOffset.UTC));
        member = companyMemberRepository.saveAndFlush(member);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, role));
        return member;
    }

    protected DriverProfile saveDriver(BusCompany company) {
        CompanyMember member = addMember(company, saveUser("Tài xế P05"), CompanyMemberRoleType.DRIVER);
        String u = unique();
        DriverProfile profile = new DriverProfile();
        profile.setMembership(member);
        profile.setEmployeeCode("TX-P05-" + u);
        profile.setLicenseNumber("GPLX-P05-" + u);
        profile.setLicenseClass("D2");
        profile.setLicenseExpiresOn(LocalDate.now().plusYears(2));
        profile.setStatus(DriverProfileStatus.ACTIVE);
        return driverProfileRepository.saveAndFlush(profile);
    }

    protected Route saveRoute(BusCompany company) {
        String u = unique();
        Route route = new Route();
        route.setCompany(company);
        route.setCode("R-P05-" + u);
        route.setName("P05 Route " + u);
        route.setOriginArea(area("P05A-" + u));
        route.setDestinationArea(area("P05B-" + u));
        route.setDistanceKm(new BigDecimal("90.00"));
        route.setDurationMinutes(120);
        route.setBaseFareAmount(150_000L);
        route.setStatus(RouteStatus.ACTIVE);
        return routeRepository.saveAndFlush(route);
    }

    protected Vehicle saveVehicle(BusCompany company, int capacity) {
        String u = unique();
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("51B-P05-" + u);
        vehicle.setVehicleModel("P05 Coach " + u);
        vehicle.setPassengerCapacity(capacity);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);
        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("P05 Layout " + u);
        layout = seatLayoutRepository.saveAndFlush(layout);
        for (int i = 1; i <= capacity; i++) {
            SeatLayoutSeat seat = new SeatLayoutSeat();
            seat.setSeatLayout(layout);
            seat.setSeatCode("A" + i);
            seat.setRowNo(i);
            seat.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(seat);
        }
        return vehicle;
    }

    protected Trip saveTrip(Route route, String code, OffsetDateTime departureAt, TripStatus status, TripSalesStatus salesStatus) {
        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode(code);
        trip.setFareAmount(150_000L);
        trip.setCurrency("VND");
        trip.setDepartureAt(departureAt);
        trip.setExpectedArrivalAt(departureAt.plusHours(2));
        trip.setBookingCutoffAt(departureAt.minusMinutes(30));
        trip.setDriverWage(0L);
        trip.setStatus(status);
        trip.setSalesStatus(salesStatus);
        return tripRepository.saveAndFlush(trip);
    }

    protected TripVehicleAssignment assignVehicleRaw(Trip trip, Vehicle vehicle, UserAccount actor) {
        TripVehicleAssignment assignment = new TripVehicleAssignment();
        assignment.setTrip(trip);
        assignment.setVehicle(vehicle);
        assignment.setStatus(VehicleAssignmentStatus.ACTIVE);
        assignment.setAssignedBy(actor);
        assignment.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return vehicleAssignmentRepository.saveAndFlush(assignment);
    }

    protected TripDriverAssignment assignDriverRaw(Trip trip, DriverProfile driver, UserAccount actor) {
        TripDriverAssignment assignment = new TripDriverAssignment();
        assignment.setTrip(trip);
        assignment.setDriverProfile(driver);
        assignment.setDutyRole(DriverDutyRole.PRIMARY);
        assignment.setAssignmentStatus(DriverAssignmentStatus.ASSIGNED);
        assignment.setAssignedBy(actor);
        assignment.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return driverAssignmentRepository.saveAndFlush(assignment);
    }

    private Area area(String code) {
        Area area = new Area();
        area.setCode(code);
        area.setName("Khu vực " + code);
        area.setAreaType("CITY");
        area.setStatus(AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(area);
    }
}
