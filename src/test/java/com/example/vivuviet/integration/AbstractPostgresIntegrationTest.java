package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.booking.TripSeatRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.security.JwtService;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import com.example.vivuviet.util.Enums.DriverAssignmentStatus;
import com.example.vivuviet.util.Enums.DriverDutyRole;
import com.example.vivuviet.util.Enums.DriverProfileStatus;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.RouteStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.TripSalesStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import com.example.vivuviet.util.Enums.VehicleAssignmentStatus;
import com.example.vivuviet.util.Enums.VehicleStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Base cho các test chạy PostgreSQL 16 thật qua Testcontainers:
 * Flyway chạy đúng V1..V8 (không tắt), Hibernate validate schema thật.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@Testcontainers(disabledWithoutDocker = true)
@SuppressWarnings("resource")
abstract class AbstractPostgresIntegrationTest {

    private static final class PostgresHolder {
        private static final PostgreSQLContainer POSTGRES = startContainer();

        private static PostgreSQLContainer startContainer() {
            PostgreSQLContainer container = new PostgreSQLContainer("postgres:16-alpine");
            container.start();
            return container;
        }
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> PostgresHolder.POSTGRES.getJdbcUrl());
        registry.add("spring.datasource.username", () -> PostgresHolder.POSTGRES.getUsername());
        registry.add("spring.datasource.password", () -> PostgresHolder.POSTGRES.getPassword());
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.locations", () -> "classpath:db/migration");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired protected JwtService jwtService;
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
    @Autowired protected TripSeatRepository tripSeatRepository;
    @Autowired protected BookingRepository bookingRepository;
    @Autowired protected TicketRepository ticketRepository;

    protected String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected String phone7() {
        return UUID.randomUUID().toString().replaceAll("[^0-9]", "7").substring(0, 7);
    }

    protected UserAccount saveUser(String fullName) {
        String u = uniqueSuffix();
        UserAccount user = new UserAccount();
        user.setFullName(fullName);
        user.setEmail("pg-" + u + "@a.test");
        user.setPhone("09" + phone7());
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    protected String tokenFor(UserAccount user) {
        return jwtService.generateAccessToken(user.getId(), List.of("ROLE_CUSTOMER"));
    }

    protected Area saveArea(String name) {
        String u = uniqueSuffix();
        Area area = new Area();
        area.setCode("PG-" + u);
        area.setName(name);
        area.setAreaType("CITY");
        area.setStatus(com.example.vivuviet.util.Enums.AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(area);
    }

    protected BusCompany saveCompany(String name) {
        String u = uniqueSuffix();
        BusCompany company = new BusCompany();
        company.setName(name + " " + u);
        company.setSlug("pg-bus-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        return busCompanyRepository.saveAndFlush(company);
    }

    protected UserAccount addMember(BusCompany company, CompanyMemberRoleType... roles) {
        UserAccount user = saveUser("Member " + uniqueSuffix());
        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setJoinedAt(OffsetDateTime.now(ZoneOffset.UTC));
        member = companyMemberRepository.saveAndFlush(member);
        for (CompanyMemberRoleType role : roles) {
            companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, role));
        }
        return user;
    }

    protected DriverProfile saveDriverProfile(UserAccount user, BusCompany company) {
        CompanyMember member = companyMemberRepository
                .findByCompanyIdAndUserId(company.getId(), user.getId())
                .orElseGet(() -> {
                    CompanyMember created = new CompanyMember();
                    created.setCompany(company);
                    created.setUser(user);
                    created.setStatus(CompanyMemberStatus.ACTIVE);
                    return companyMemberRepository.saveAndFlush(created);
                });
        if (companyMemberRoleRepository.findById(new CompanyMemberRole.Id(member.getId(), CompanyMemberRoleType.DRIVER)).isEmpty()) {
            companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, CompanyMemberRoleType.DRIVER));
        }
        String u = uniqueSuffix();
        DriverProfile profile = new DriverProfile();
        profile.setMembership(member);
        profile.setEmployeeCode("TX-" + u);
        profile.setLicenseNumber("GPLX-" + u);
        profile.setLicenseClass("D2");
        profile.setLicenseExpiresOn(LocalDate.now().plusYears(3));
        profile.setStatus(DriverProfileStatus.ACTIVE);
        return driverProfileRepository.saveAndFlush(profile);
    }

    protected Route saveRoute(BusCompany company, Area origin, Area destination) {
        String u = uniqueSuffix();
        Route route = new Route();
        route.setCompany(company);
        route.setCode("R-" + u);
        route.setName("Tuyến " + u);
        route.setOriginArea(origin);
        route.setDestinationArea(destination);
        route.setDistanceKm(new java.math.BigDecimal("120.00"));
        route.setDurationMinutes(150);
        route.setBaseFareAmount(120_000L);
        route.setStatus(RouteStatus.ACTIVE);
        return routeRepository.saveAndFlush(route);
    }

    protected Vehicle saveVehicle(BusCompany company, int capacity, String... seatCodes) {
        String u = uniqueSuffix();
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("51B-" + u);
        vehicle.setVehicleModel("Test Coach " + u);
        vehicle.setPassengerCapacity(capacity);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);

        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("Sơ đồ " + capacity + " chỗ " + u);
        layout = seatLayoutRepository.saveAndFlush(layout);
        int row = 1;
        for (String code : seatCodes) {
            SeatLayoutSeat seat = new SeatLayoutSeat();
            seat.setSeatLayout(layout);
            seat.setSeatCode(code);
            seat.setRowNo(row);
            seat.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(seat);
            row++;
        }
        return vehicle;
    }

    protected Trip saveTrip(Route route, String code, OffsetDateTime departureAt, TripStatus status, TripSalesStatus salesStatus) {
        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode(code);
        trip.setFareAmount(route.getBaseFareAmount());
        trip.setCurrency("VND");
        trip.setDepartureAt(departureAt);
        trip.setExpectedArrivalAt(departureAt.plusHours(3));
        trip.setBookingCutoffAt(departureAt.minusMinutes(30));
        trip.setDriverWage(0L);
        trip.setStatus(status);
        trip.setSalesStatus(salesStatus);
        return tripRepository.saveAndFlush(trip);
    }

    protected TripVehicleAssignment assignVehicle(Trip trip, Vehicle vehicle, UserAccount actor) {
        TripVehicleAssignment assignment = new TripVehicleAssignment();
        assignment.setTrip(trip);
        assignment.setVehicle(vehicle);
        assignment.setStatus(VehicleAssignmentStatus.ACTIVE);
        assignment.setAssignedBy(actor);
        assignment.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return vehicleAssignmentRepository.saveAndFlush(assignment);
    }

    protected TripDriverAssignment assignDriver(Trip trip, DriverProfile driver, UserAccount actor) {
        TripDriverAssignment assignment = new TripDriverAssignment();
        assignment.setTrip(trip);
        assignment.setDriverProfile(driver);
        assignment.setDutyRole(DriverDutyRole.PRIMARY);
        assignment.setAssignmentStatus(DriverAssignmentStatus.ACCEPTED);
        assignment.setAssignedBy(actor);
        assignment.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        assignment.setAcceptedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return driverAssignmentRepository.saveAndFlush(assignment);
    }

    protected List<TripSeat> snapshotSeats(Trip trip, Vehicle vehicle, String... seatCodes) {
        List<TripSeat> seats = new ArrayList<>();
        int row = 1;
        for (String code : seatCodes) {
            TripSeat seat = new TripSeat();
            seat.setTrip(trip);
            seat.setSeatCode(code);
            seat.setRowNo(row);
            seat.setColumnNo(1);
            seats.add(tripSeatRepository.saveAndFlush(seat));
            row++;
        }
        return seats;
    }

    protected Booking saveBooking(Trip trip, UserAccount customer, BookingStatus status, OffsetDateTime holdExpiresAt) {
        String u = uniqueSuffix();
        Booking booking = new Booking();
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setBookingCode("BK" + u.toUpperCase());
        booking.setContactName(customer.getFullName());
        booking.setContactPhone(customer.getPhone());
        booking.setStatus(status);
        booking.setHoldExpiresAt(holdExpiresAt);
        return bookingRepository.saveAndFlush(booking);
    }

    protected Ticket saveTicket(Booking booking, TripSeat seat, TicketStatus status, long fare) {
        String u = uniqueSuffix();
        Ticket ticket = new Ticket();
        ticket.setBooking(booking);
        ticket.setTripSeat(seat);
        ticket.setTicketCode("TK" + u.toUpperCase());
        ticket.setPassengerName("Khách " + u);
        ticket.setPickupAddress("Bến xe A");
        ticket.setDropoffAddress("Bến xe B");
        ticket.setFareAmount(fare);
        ticket.setStatus(status);
        ticket.setPassengerTripStatus(PassengerTripStatus.WAITING_PICKUP);
        return ticketRepository.saveAndFlush(ticket);
    }
}
