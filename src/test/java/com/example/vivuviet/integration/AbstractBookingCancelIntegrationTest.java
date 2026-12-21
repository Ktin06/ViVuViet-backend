package com.example.vivuviet.integration;

import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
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
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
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
import com.example.vivuviet.service.booking.BookingService;
import com.example.vivuviet.service.trip.TripService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Shared HTTP fixture for BE-P07 integration tests (MockMvc, profile test / H2).
 * Each @BeforeEach creates an isolated company with 1 route, 1 vehicle (4 seats), 1 driver,
 * 1 published trip (SCHEDULED + OPEN, departure in 3 days) and 2 accounts (admin + customer).
 */
@SpringBootTest
@ActiveProfiles("test")
abstract class AbstractBookingCancelIntegrationTest {

    protected static final String PASSWORD = "Password123!";

    @Autowired protected WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") protected Filter springSecurityFilterChain;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected JwtService jwtService;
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
    @Autowired protected TripSeatRepository tripSeatRepository;
    @Autowired protected TripVehicleAssignmentRepository tripVehicleAssignmentRepository;
    @Autowired protected TripDriverAssignmentRepository tripDriverAssignmentRepository;
    @Autowired protected BookingRepository bookingRepository;
    @Autowired protected TicketRepository ticketRepository;
    @Autowired protected TicketCollectionRepository ticketCollectionRepository;
    @Autowired protected BookingService bookingService;
    @Autowired protected TripService tripService;

    protected MockMvc mockMvc;
    protected BusCompany company;
    protected UserAccount admin;
    protected UserAccount customer;
    protected String adminToken;
    protected String customerToken;
    protected Route route;
    protected Vehicle vehicle;
    protected DriverProfile driverProfile;
    protected Trip trip;
    protected TripSeat seatA1;
    protected TripSeat seatA2;
    protected TripSeat seatA3;
    protected TripSeat seatA4;
    protected String unique;

    @BeforeEach
    void baseSetUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
        unique = UUID.randomUUID().toString().substring(0, 8);

        company = new BusCompany();
        company.setName("P07 Bus " + unique);
        company.setSlug("p07-" + unique);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        admin = saveUser("Admin P07 " + unique);
        addMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);

        driverProfile = saveDriver(company);

        vehicle = saveVehicle(company, 4);
        route = saveRoute(company);

        OffsetDateTime departure = OffsetDateTime.now(ZoneOffset.ofHours(7))
                .plusDays(3).withHour(8).withMinute(0).withSecond(0).withNano(0);
        trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode("P07-" + unique);
        trip.setFareAmount(150_000L);
        trip.setCurrency("VND");
        trip.setDepartureAt(departure);
        trip.setExpectedArrivalAt(departure.plusHours(2));
        trip.setBookingCutoffAt(departure.minusMinutes(30));
        trip.setDriverWage(200_000L);
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip = tripRepository.saveAndFlush(trip);

        TripVehicleAssignment va = new TripVehicleAssignment();
        va.setTrip(trip);
        va.setVehicle(vehicle);
        va.setStatus(VehicleAssignmentStatus.ACTIVE);
        va.setAssignedBy(admin);
        va.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripVehicleAssignmentRepository.saveAndFlush(va);

        TripDriverAssignment da = new TripDriverAssignment();
        da.setTrip(trip);
        da.setDriverProfile(driverProfile);
        da.setDutyRole(DriverDutyRole.PRIMARY);
        da.setAssignmentStatus(DriverAssignmentStatus.ASSIGNED);
        da.setAssignedBy(admin);
        da.setAssignedAt(OffsetDateTime.now(ZoneOffset.UTC));
        tripDriverAssignmentRepository.saveAndFlush(da);

        seatA1 = snapshotSeat(trip, "A1", 1);
        seatA2 = snapshotSeat(trip, "A2", 2);
        seatA3 = snapshotSeat(trip, "A3", 3);
        seatA4 = snapshotSeat(trip, "A4", 4);

        customer = saveUser("Khách P07 " + unique);
        customerToken = jwtService.generateAccessToken(customer.getId(), List.of());
        adminToken = jwtService.generateAccessToken(admin.getId(), List.of("COMPANY_ADMIN:" + company.getId()));
    }

    protected String createBooking(boolean confirm, TripSeat... seats) {
        String body = createBookingBody(seats);
        try {
            MvcResult res = mockMvc.perform(post("/me/bookings")
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andReturn();
            String bookingId = objectMapper.readTree(res.getResponse().getContentAsString())
                    .path("wsResponse").path("id").asText();
            if (confirm) {
                mockMvc.perform(post("/me/bookings/" + bookingId + "/confirm")
                                .header("Authorization", "Bearer " + customerToken))
                        .andExpect(status().isOk());
            }
            return bookingId;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to create booking in fixture", ex);
        }
    }

    protected String createBookingBody(TripSeat... seats) {
        StringBuilder passengers = new StringBuilder();
        for (int i = 0; i < seats.length; i++) {
            if (i > 0) passengers.append(',');
            passengers.append("""
                    {"seatId":"%s","passengerName":"Hành khách %d","pickupAddress":"Bến xe Mỹ Đình","dropoffAddress":"Bến xe Nội Bài"}
                    """.formatted(seats[i].getId(), i + 1));
        }
        return """
                {"wsRequest":{"tripId":"%s","contactName":"Khách P07","contactPhone":"0912345678","passengers":[%s]}}
                """.formatted(trip.getId(), passengers);
    }

    protected String cancelBookingBody(String reasonJsonValue) {
        if (reasonJsonValue == null) {
            return "{\"wsRequest\":{}}";
        }
        return "{\"wsRequest\":{\"reason\":" + reasonJsonValue + "}}";
    }

    protected String cancelTripBody(String reason, String description) {
        String desc = description == null ? "" : ",\"description\":\"" + description + "\"";
        String reasonPart = reason == null ? "" : "\"reason\":\"" + reason + "\"";
        if (reason == null) {
            return "{\"wsRequest\":{" + desc.substring(1) + "}}";
        }
        return "{\"wsRequest\":{" + reasonPart + desc + "}}";
    }

    protected MvcResult postCustomerCancel(String bookingId, String body, boolean withBody) throws Exception {
        var request = post("/me/bookings/" + bookingId + "/cancel")
                .header("Authorization", "Bearer " + customerToken);
        if (withBody) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request).andReturn();
    }

    protected MvcResult postAdminCancel(String bookingId, String body) throws Exception {
        return mockMvc.perform(post("/bus-companies/" + company.getId() + "/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
    }

    protected MvcResult performTripCancel(String body, boolean withBody) throws Exception {
        var request = post("/bus-companies/" + company.getId() + "/trips/" + trip.getId() + "/cancel")
                .header("Authorization", "Bearer " + adminToken);
        if (withBody) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request).andReturn();
    }

    protected void confirmTripStillOpen() {
        Trip reloaded = tripRepository.findById(trip.getId()).orElseThrow();
        if (reloaded.getStatus() != TripStatus.SCHEDULED || reloaded.getSalesStatus() != TripSalesStatus.OPEN) {
            throw new AssertionError("Trip must stay SCHEDULED + OPEN after rejected cancel, got "
                    + reloaded.getStatus() + "/" + reloaded.getSalesStatus());
        }
    }

    protected com.example.vivuviet.dto.request.booking.CancelBookingRequest adminCancelRequest(String reason) {
        com.example.vivuviet.dto.request.booking.CancelBookingRequest request = new com.example.vivuviet.dto.request.booking.CancelBookingRequest();
        request.setReason(reason);
        return request;
    }

    protected Booking reloadBooking(String bookingId) {
        return bookingRepository.findById(UUID.fromString(bookingId)).orElseThrow();
    }

    protected List<Ticket> ticketsOf(String bookingId) {
        return ticketRepository.findAllByBookingId(UUID.fromString(bookingId));
    }

    protected long countCollections(String bookingId) {
        return ticketCollectionRepository.findAllByTicketIdInWithCollector(
                        ticketsOf(bookingId).stream().map(Ticket::getId).toList()).size();
    }

    protected TicketCollection recordCollection(String bookingId, long amount) {
        return recordCollectionForTicket(ticketsOf(bookingId).get(0), amount);
    }

    protected TicketCollection recordCollectionForTicket(Ticket ticket, long amount) {
        TicketCollection collection = new TicketCollection();
        collection.setTicket(ticket);
        collection.setCollectedAmount(amount);
        collection.setCollectedAt(OffsetDateTime.now(ZoneOffset.UTC));
        collection.setCollectedBy(admin);
        return ticketCollectionRepository.saveAndFlush(collection);
    }

    protected UserAccount saveUser(String fullName) {
        UserAccount user = new UserAccount();
        user.setFullName(fullName);
        user.setEmail("p07-" + UUID.randomUUID().toString().substring(0, 8) + "@a.test");
        user.setPhone("09" + uniqueDigits());
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    private static final java.util.concurrent.atomic.AtomicInteger PHONE_SEQ = new java.util.concurrent.atomic.AtomicInteger(0);

    protected String uniqueDigits() {
        int seq = PHONE_SEQ.incrementAndGet();
        long millis = System.currentTimeMillis() % 100_000L;
        return String.format("%05d%02d", millis, seq % 100);
    }

    protected void addMember(BusCompany targetCompany, UserAccount user, CompanyMemberRoleType role) {
        CompanyMember member = new CompanyMember();
        member.setCompany(targetCompany);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setJoinedAt(OffsetDateTime.now(ZoneOffset.UTC));
        member = companyMemberRepository.saveAndFlush(member);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, role));
    }

    protected DriverProfile saveDriver(BusCompany targetCompany) {
        UserAccount user = saveUser("Driver P07 " + unique);
        addMember(targetCompany, user, CompanyMemberRoleType.DRIVER);
        DriverProfile profile = new DriverProfile();
        profile.setMembership(companyMemberRepository.findByCompanyIdAndUserId(targetCompany.getId(), user.getId()).orElseThrow());
        profile.setEmployeeCode("TX-P07-" + UUID.randomUUID().toString().substring(0, 6));
        profile.setLicenseNumber("GPLX-P07-" + UUID.randomUUID().toString().substring(0, 6));
        profile.setLicenseClass("D2");
        profile.setLicenseExpiresOn(java.time.LocalDate.now().plusYears(2));
        profile.setStatus(DriverProfileStatus.ACTIVE);
        return driverProfileRepository.saveAndFlush(profile);
    }

    protected Vehicle saveVehicle(BusCompany targetCompany, int capacity) {
        Vehicle v = new Vehicle();
        v.setCompany(targetCompany);
        v.setPlateNormalized("51P07" + UUID.randomUUID().toString().substring(0, 5).toUpperCase());
        v.setVehicleModel("P07 Coach");
        v.setPassengerCapacity(capacity);
        v.setStatus(VehicleStatus.ACTIVE);
        v = vehicleRepository.saveAndFlush(v);
        SeatLayout layout = new SeatLayout();
        layout.setVehicle(v);
        layout.setName("P07 Layout " + UUID.randomUUID().toString().substring(0, 6));
        layout = seatLayoutRepository.saveAndFlush(layout);
        for (int i = 1; i <= capacity; i++) {
            SeatLayoutSeat s = new SeatLayoutSeat();
            s.setSeatLayout(layout);
            s.setSeatCode("A" + i);
            s.setRowNo(i);
            s.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(s);
        }
        return v;
    }

    protected Route saveRoute(BusCompany targetCompany) {
        Area origin = new Area();
        origin.setCode("P07A-" + unique);
        origin.setName("Hà Nội");
        origin.setAreaType("CITY");
        origin.setStatus(AreaStatus.ACTIVE);
        origin = areaRepository.saveAndFlush(origin);
        Area dest = new Area();
        dest.setCode("P07B-" + unique);
        dest.setName("Hải Phòng");
        dest.setAreaType("CITY");
        dest.setStatus(AreaStatus.ACTIVE);
        dest = areaRepository.saveAndFlush(dest);
        Route r = new Route();
        r.setCompany(targetCompany);
        r.setCode("R-P07-" + unique);
        r.setName("HN-HP " + unique);
        r.setOriginArea(origin);
        r.setDestinationArea(dest);
        r.setDistanceKm(new BigDecimal("100.00"));
        r.setDurationMinutes(120);
        r.setBaseFareAmount(150_000L);
        r.setStatus(RouteStatus.ACTIVE);
        return routeRepository.saveAndFlush(r);
    }

    protected TripSeat snapshotSeat(Trip t, String code, int row) {
        TripSeat seat = new TripSeat();
        seat.setTrip(t);
        seat.setSeatCode(code);
        seat.setRowNo(row);
        seat.setColumnNo(1);
        return tripSeatRepository.saveAndFlush(seat);
    }

    protected void markPassengerStatus(String bookingId, PassengerTripStatus status) {
        Ticket ticket = ticketsOf(bookingId).get(0);
        ticket.setPassengerTripStatus(status);
        ticketRepository.saveAndFlush(ticket);
    }
}
