package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripVehicleAssignment;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.util.Enums.AreaStatus;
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
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Shared MockMvc fixture for BE-P08/BE-P09/BE-P10 integration tests on the H2 test profile.
 * Each test gets isolated data: company, admin, driver, route, vehicle (4 seats) and helpers to
 * create trips, seats and bookings.
 */
@SpringBootTest
@ActiveProfiles("test")
abstract class AbstractAnhApiIntegrationTest {

    @Autowired protected WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") protected Filter springSecurityFilterChain;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected org.springframework.beans.factory.ObjectProvider<com.example.vivuviet.security.JwtService> jwtServiceProvider;
    @Autowired protected com.example.vivuviet.repository.auth.UserRepository userRepository;
    @Autowired protected com.example.vivuviet.repository.company.BusCompanyRepository busCompanyRepository;
    @Autowired protected com.example.vivuviet.repository.company.CompanyMemberRepository companyMemberRepository;
    @Autowired protected com.example.vivuviet.repository.company.CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired protected com.example.vivuviet.repository.company.DriverProfileRepository driverProfileRepository;
    @Autowired protected com.example.vivuviet.repository.route.AreaRepository areaRepository;
    @Autowired protected com.example.vivuviet.repository.route.RouteRepository routeRepository;
    @Autowired protected com.example.vivuviet.repository.vehicle.VehicleRepository vehicleRepository;
    @Autowired protected com.example.vivuviet.repository.vehicle.SeatLayoutRepository seatLayoutRepository;
    @Autowired protected com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Autowired protected com.example.vivuviet.repository.trip.TripRepository tripRepository;
    @Autowired protected com.example.vivuviet.repository.booking.TripSeatRepository tripSeatRepository;
    @Autowired protected com.example.vivuviet.repository.trip.TripVehicleAssignmentRepository tripVehicleAssignmentRepository;
    @Autowired protected com.example.vivuviet.repository.trip.TripDriverAssignmentRepository tripDriverAssignmentRepository;
    @Autowired protected com.example.vivuviet.repository.booking.BookingRepository bookingRepository;
    @Autowired protected com.example.vivuviet.repository.booking.TicketRepository ticketRepository;
    @Autowired protected com.example.vivuviet.repository.booking.TicketCollectionRepository ticketCollectionRepository;
    @Autowired protected com.example.vivuviet.service.trip.TripService tripService;
    @Autowired protected com.example.vivuviet.service.booking.BookingService bookingService;

    protected MockMvc mockMvc;
    protected String unique;
    protected BusCompany company;
    protected UserAccount admin;
    protected String adminToken;
    protected Route route;
    protected Vehicle vehicle;
    protected DriverProfile driverProfile;
    protected UserAccount driverUser;
    protected Trip publishedTrip;

    @BeforeEach
    void baseSetUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
        unique = UUID.randomUUID().toString().substring(0, 8);

        company = new BusCompany();
        company.setName("Anh API Bus " + unique);
        company.setSlug("anh-api-" + unique);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        admin = saveUser("Admin Anh API " + unique);
        addMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);
        adminToken = jwtService().generateAccessToken(admin.getId(), List.of("COMPANY_ADMIN:" + company.getId()));

        driverUser = saveUser("Driver Anh API " + unique);
        addMember(company, driverUser, CompanyMemberRoleType.DRIVER);
        driverProfile = new DriverProfile();
        driverProfile.setMembership(companyMemberRepository
                .findByCompanyIdAndUserId(company.getId(), driverUser.getId()).orElseThrow());
        driverProfile.setEmployeeCode("TX-A-" + UUID.randomUUID().toString().substring(0, 6));
        driverProfile.setLicenseNumber("GPLX-A-" + UUID.randomUUID().toString().substring(0, 6));
        driverProfile.setLicenseClass("D2");
        driverProfile.setLicenseExpiresOn(java.time.LocalDate.now().plusYears(2));
        driverProfile.setStatus(DriverProfileStatus.ACTIVE);
        driverProfile = driverProfileRepository.saveAndFlush(driverProfile);

        vehicle = saveVehicle(company, "A1", "A2", "A3", "A4");
        route = saveRoute(company);
        publishedTrip = newTrip("PUB-" + unique, OffsetDateTime.now(ZoneOffset.UTC).plusDays(3),
                TripStatus.SCHEDULED, TripSalesStatus.OPEN);
        assignVehicleRaw(publishedTrip, vehicle);
        assignDriverRaw(publishedTrip, driverProfile);
        snapshotSeats(publishedTrip, "A1", "A2", "A3", "A4");
    }

    protected com.example.vivuviet.security.JwtService jwtService() {
        return jwtServiceProvider.getObject();
    }

    protected UserAccount saveUser(String fullName) {
        UserAccount user = new UserAccount();
        user.setFullName(fullName);
        user.setEmail("anh-api-" + UUID.randomUUID().toString().substring(0, 10) + "@a.test");
        user.setPhone("09" + phoneDigits());
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    private static final java.util.concurrent.atomic.AtomicInteger SEQ = new java.util.concurrent.atomic.AtomicInteger(0);

    protected String phoneDigits() {
        int seq = SEQ.incrementAndGet();
        long millis = System.currentTimeMillis() % 100_000L;
        return String.format("%05d%02d", millis, seq % 100);
    }

    protected String customerTokenFor(UserAccount user) {
        return jwtService().generateAccessToken(user.getId(), List.of());
    }

    protected void addMember(BusCompany targetCompany, UserAccount user, CompanyMemberRoleType role) {
        var member = new com.example.vivuviet.entity.company.CompanyMember();
        member.setCompany(targetCompany);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setJoinedAt(OffsetDateTime.now(ZoneOffset.UTC));
        member = companyMemberRepository.saveAndFlush(member);
        companyMemberRoleRepository.saveAndFlush(
                new com.example.vivuviet.entity.company.CompanyMemberRole(member, role));
    }

    protected Vehicle saveVehicle(BusCompany targetCompany, String... seatCodes) {
        Vehicle v = new Vehicle();
        v.setCompany(targetCompany);
        v.setPlateNormalized("51A" + UUID.randomUUID().toString().substring(0, 5).toUpperCase());
        v.setVehicleModel("Anh API Coach");
        v.setPassengerCapacity(seatCodes.length);
        v.setStatus(VehicleStatus.ACTIVE);
        v = vehicleRepository.saveAndFlush(v);
        var layout = new com.example.vivuviet.entity.vehicle.SeatLayout();
        layout.setVehicle(v);
        layout.setName("Anh API Layout " + UUID.randomUUID().toString().substring(0, 6));
        layout = seatLayoutRepository.saveAndFlush(layout);
        int row = 1;
        for (String code : seatCodes) {
            var seat = new com.example.vivuviet.entity.vehicle.SeatLayoutSeat();
            seat.setSeatLayout(layout);
            seat.setSeatCode(code);
            seat.setRowNo(row++);
            seat.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(seat);
        }
        return v;
    }

    protected Route saveRoute(BusCompany targetCompany) {
        Area origin = area("Hà Nội");
        Area dest = area("Hải Phòng");
        Route r = new Route();
        r.setCompany(targetCompany);
        r.setCode("R-A-" + UUID.randomUUID().toString().substring(0, 6));
        r.setName("Anh API Route " + unique);
        r.setOriginArea(origin);
        r.setDestinationArea(dest);
        r.setDistanceKm(new BigDecimal("100.00"));
        r.setDurationMinutes(120);
        r.setBaseFareAmount(150_000L);
        r.setStatus(RouteStatus.ACTIVE);
        return routeRepository.saveAndFlush(r);
    }

    protected Area area(String name) {
        Area area = new Area();
        area.setCode("AA-" + UUID.randomUUID().toString().substring(0, 8));
        area.setName(name);
        area.setAreaType("CITY");
        area.setStatus(AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(area);
    }

    protected Trip newTrip(String code, OffsetDateTime departureAt, TripStatus status, TripSalesStatus salesStatus) {
        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode(code);
        trip.setFareAmount(150_000L);
        trip.setCurrency("VND");
        trip.setDepartureAt(departureAt);
        trip.setExpectedArrivalAt(departureAt.plusHours(2));
        trip.setBookingCutoffAt(departureAt.minusMinutes(30));
        trip.setDriverWage(350_000L);
        trip.setStatus(status);
        trip.setSalesStatus(salesStatus);
        return tripRepository.saveAndFlush(trip);
    }

    protected void assignVehicleRaw(Trip trip, Vehicle v) {
        var a = new TripVehicleAssignment();
        a.setTrip(trip);
        a.setVehicle(v);
        a.setStatus(VehicleAssignmentStatus.ACTIVE);
        a.setAssignedBy(admin);
        a.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripVehicleAssignmentRepository.saveAndFlush(a);
    }

    protected void assignDriverRaw(Trip trip, DriverProfile driver) {
        var a = new TripDriverAssignment();
        a.setTrip(trip);
        a.setDriverProfile(driver);
        a.setDutyRole(DriverDutyRole.PRIMARY);
        a.setAssignmentStatus(DriverAssignmentStatus.ASSIGNED);
        a.setAssignedBy(admin);
        a.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripDriverAssignmentRepository.saveAndFlush(a);
    }

    protected java.util.List<TripSeat> snapshotSeats(Trip trip, String... seatCodes) {
        List<TripSeat> seats = new ArrayList<>();
        int row = 1;
        for (String code : seatCodes) {
            TripSeat seat = new TripSeat();
            seat.setTrip(trip);
            seat.setSeatCode(code);
            seat.setRowNo(row++);
            seat.setColumnNo(1);
            seats.add(tripSeatRepository.saveAndFlush(seat));
        }
        return seats;
    }

    protected TripSeat seatOf(Trip trip, String seatCode) {
        return tripSeatRepository.findAllByTripIdOrderByRowNoAscColumnNoAsc(trip.getId()).stream()
                .filter(s -> s.getSeatCode().equals(seatCode))
                .findFirst()
                .orElseThrow();
    }

    protected Booking saveBookingEntity(Trip trip, UserAccount customer, BookingStatus status) {
        Booking booking = new Booking();
        booking.setTrip(trip);
        booking.setCustomer(customer);
        booking.setBookingCode("BK" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        booking.setContactName(customer.getFullName());
        booking.setContactPhone(customer.getPhone());
        booking.setStatus(status);
        booking.setHoldExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        return bookingRepository.saveAndFlush(booking);
    }

    protected Ticket saveTicketEntity(Booking booking, TripSeat seat, TicketStatus status, long fare) {
        Ticket ticket = new Ticket();
        ticket.setBooking(booking);
        ticket.setTripSeat(seat);
        ticket.setTicketCode("TK" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        ticket.setPassengerName("Khách " + UUID.randomUUID().toString().substring(0, 5));
        ticket.setPickupAddress("Bến xe A");
        ticket.setDropoffAddress("Bến xe B");
        ticket.setFareAmount(fare);
        ticket.setStatus(status);
        ticket.setPassengerTripStatus(PassengerTripStatus.WAITING_PICKUP);
        return ticketRepository.saveAndFlush(ticket);
    }

    protected com.example.vivuviet.entity.booking.TicketCollection saveCollection(Ticket ticket, long amount) {
        var collection = new com.example.vivuviet.entity.booking.TicketCollection();
        collection.setTicket(ticket);
        collection.setCollectedAmount(amount);
        collection.setCollectedAt(OffsetDateTime.now(ZoneOffset.UTC));
        collection.setCollectedBy(admin);
        return ticketCollectionRepository.saveAndFlush(collection);
    }

    protected JsonNode getJson(String url, String token) throws Exception {
        MvcResult res = mockMvc.perform(get(url)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    protected JsonNode getPublicJson(String url) throws Exception {
        MvcResult res = mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    protected MvcResult postJson(String url, String token, String body) throws Exception {
        return mockMvc.perform(post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
    }

    protected String bookingBody(Trip trip, TripSeat... seats) {
        StringBuilder passengers = new StringBuilder();
        for (int i = 0; i < seats.length; i++) {
            if (i > 0) passengers.append(',');
            passengers.append("""
                    {"seatId":"%s","passengerName":"Hành khách %d","pickupAddress":"Bến xe A","dropoffAddress":"Bến xe B"}
                    """.formatted(seats[i].getId(), i + 1));
        }
        return """
                {"wsRequest":{"tripId":"%s","contactName":"Khách Anh API","contactPhone":"0912345678","passengers":[%s]}}
                """.formatted(trip.getId(), passengers);
    }

    protected String createBookingViaHttp(Trip trip, String customerToken, TripSeat... seats) throws Exception {
        MvcResult res = postJson("/me/bookings", customerToken, bookingBody(trip, seats));
        assertThat(res.getResponse().getStatus()).as(res.getResponse().getContentAsString()).isEqualTo(200);
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText();
    }

    protected void confirmViaHttp(String bookingId, String customerToken) throws Exception {
        MvcResult res = mockMvc.perform(post("/me/bookings/" + bookingId + "/confirm")
                        .header("Authorization", "Bearer " + customerToken))
                .andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
    }

    /** Recursively collects keys present in a JSON tree. */
    protected void collectKeys(JsonNode node, java.util.Set<String> keys) {
        if (node.isObject()) {
            node.properties().forEach(e -> {
                keys.add(e.getKey());
                collectKeys(e.getValue(), keys);
            });
        } else if (node.isArray()) {
            node.forEach(child -> collectKeys(child, keys));
        }
    }

    /** Checks whether a key appears anywhere in a JSON tree. */
    protected boolean hasKey(JsonNode node, String key) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        collectKeys(node, keys);
        return keys.contains(key);
    }

}
