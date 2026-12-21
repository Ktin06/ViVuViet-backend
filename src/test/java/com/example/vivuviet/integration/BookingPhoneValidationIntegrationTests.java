package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.util.Enums.AreaStatus;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import com.example.vivuviet.util.Enums.DriverProfileStatus;
import com.example.vivuviet.util.Enums.RouteStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import com.example.vivuviet.util.Enums.VehicleStatus;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BE-P06 (BUG-10, F-10, F-28, TC-VAL-03): HTTP that qua MockMvc tren profile test (H2) —
 * SĐT rác bị bean validation chặn 400 trước khi xuống service/DB, không tạo vé, ghế còn trống;
 * SĐT hợp lệ 201/200; ghế đã có người giữ → 409 message ghế; SĐT trùng giữa 2 booking vẫn thành công.
 */
@SpringBootTest
@ActiveProfiles("test")
class BookingPhoneValidationIntegrationTests {

    @Autowired private WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private DriverProfileRepository driverProfileRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private RouteRepository routeRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private SeatLayoutRepository seatLayoutRepository;
    @Autowired private SeatLayoutSeatRepository seatLayoutSeatRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private TicketRepository ticketRepository;

    private MockMvc mockMvc;

    private String custToken;
    private String adminToken;
    private UserAccount customer;
    private UUID companyId;
    private UUID tripId;
    private UUID seatA1;
    private UUID seatA2;
    private String digits;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();

        String u = UUID.randomUUID().toString().substring(0, 8);
        digits = (u.replaceAll("[^0-9]", "8") + "8888888").substring(0, 7);

        Area origin = area("P06A-" + u, "Hà Nội");
        Area destination = area("P06B-" + u, "Ninh Bình");

        BusCompany company = new BusCompany();
        company.setName("P06 Bus " + u);
        company.setSlug("p06-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);
        companyId = company.getId();

        UserAccount admin = saveUser("p06-adm-" + u + "@a.test", "091" + digits, "P06 Admin");
        addMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);

        UserAccount driverUser = saveUser("p06-drv-" + u + "@a.test", "092" + digits, "P06 Driver");
        CompanyMember driverMember = addMember(company, driverUser, CompanyMemberRoleType.DRIVER);
        DriverProfile profile = new DriverProfile();
        profile.setMembership(driverMember);
        profile.setEmployeeCode("TX-P06-" + u);
        profile.setLicenseNumber("GPLX-P06-" + u);
        profile.setLicenseClass("D2");
        profile.setLicenseExpiresOn(LocalDate.now().plusYears(2));
        profile.setStatus(DriverProfileStatus.ACTIVE);
        driverProfileRepository.saveAndFlush(profile);

        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("51P06" + digits.substring(0, 5));
        vehicle.setVehicleModel("P06 Coach");
        vehicle.setPassengerCapacity(2);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);

        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("P06 2 chỗ " + u);
        layout = seatLayoutRepository.saveAndFlush(layout);
        for (int i = 1; i <= 2; i++) {
            SeatLayoutSeat seat = new SeatLayoutSeat();
            seat.setSeatLayout(layout);
            seat.setSeatCode("A" + i);
            seat.setRowNo(i);
            seat.setColumnNo(1);
            seatLayoutSeatRepository.saveAndFlush(seat);
        }

        Route route = new Route();
        route.setCompany(company);
        route.setCode("R-P06-" + u);
        route.setName("P06 HN-NB " + u);
        route.setOriginArea(origin);
        route.setDestinationArea(destination);
        route.setDistanceKm(new BigDecimal("100.00"));
        route.setDurationMinutes(120);
        route.setBaseFareAmount(150_000L);
        route.setStatus(RouteStatus.ACTIVE);
        route = routeRepository.saveAndFlush(route);

        customer = saveUser("p06-cus-" + u + "@a.test", "093" + digits, "P06 Customer");

        adminToken = login(admin.getEmail());
        custToken = login(customer.getEmail());

        OffsetDateTime departure = OffsetDateTime.now(ZoneOffset.ofHours(7)).plusDays(2).withHour(8).withMinute(0).withSecond(0).withNano(0);
        MvcResult tripRes = mockMvc.perform(post("/bus-companies/" + companyId + "/trips")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "routeId": "%s",
                                    "tripCode": "P06-%s",
                                    "departureAt": "%s",
                                    "expectedArrivalAt": "%s",
                                    "driverWage": 200000
                                  }
                                }
                                """.formatted(route.getId(), u, departure, departure.plusHours(2))))
                .andExpect(status().isOk())
                .andReturn();
        tripId = UUID.fromString(objectMapper.readTree(tripRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        mockMvc.perform(put("/bus-companies/" + companyId + "/trips/" + tripId + "/assignment")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"vehicleId\":\"" + vehicle.getId()
                                + "\",\"driverId\":\"" + driverUser.getId() + "\"}}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/bus-companies/" + companyId + "/trips/" + tripId + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        JsonNode seats = objectMapper.readTree(mockMvc.perform(get("/trips/" + tripId + "/seats"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("wsResponse");
        seatA1 = UUID.fromString(seats.get(0).path("id").asText());
        seatA2 = UUID.fromString(seats.get(1).path("id").asText());
    }

    @Test
    void bookingWithGarbagePhone_returns400FieldErrorAndLeavesSeatFree() throws Exception {
        String body = bookingBody(seatA1, "---", null);

        MvcResult res = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("code").asInt()).isEqualTo(4);
        assertThat(root.path("message").asString()).contains("Số điện thoại không hợp lệ");

        assertThat(bookingRepository.countByTripId(tripId)).isZero();
        assertThat(ticketRepository.findAllByTripIdAndStatuses(tripId, List.of(TicketStatus.HOLDING, TicketStatus.CONFIRMED)))
                .isEmpty();

        assertThat(mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "0912345678", null)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void passengerPhoneGarbage_returns400ForNestedField() throws Exception {
        MvcResult res = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "0912345678", "---")))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertThat(res.getResponse().getContentAsString()).contains("Số điện thoại không hợp lệ");
        assertThat(bookingRepository.countByTripId(tripId)).isZero();
    }

    @Test
    void validPhone_createsBookingWithNormalizedDigits() throws Exception {
        MvcResult res = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "+84912345678", "0912345678")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.contactPhone").value("+84912345678"))
                .andExpect(jsonPath("$.wsResponse.status").value("HOLDING"))
                .andReturn();

        UUID bookingId = UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());
        List<Ticket> tickets = ticketRepository.findAllByBookingId(bookingId);
        assertThat(tickets).hasSize(1);
        assertThat(tickets.get(0).getPassengerPhone()).isEqualTo("0912345678");
        assertThat(tickets.get(0).getStatus()).isEqualTo(TicketStatus.HOLDING);
    }

    @Test
    void bookedSeatWithDifferentValidPhone_returns409SeatMessage() throws Exception {
        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "0912345678", null)))
                .andExpect(status().isOk());

        MvcResult res = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "0987654321", null)))
                .andExpect(status().isConflict())
                .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.path("message").asString()).containsIgnoringCase("ghế").contains("A1");
        assertThat(root.path("message").asString()).contains("đã có người giữ hoặc đặt");
        assertThat(ticketRepository.findAllByTripIdAndStatuses(tripId, List.of(TicketStatus.HOLDING, TicketStatus.CONFIRMED)))
                .hasSize(1);
    }

    @Test
    void samePhoneOnTwoBookings_doesNotConflictAndBothHold() throws Exception {
        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "0912345678", null)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA2, "0912345678", null)))
                .andExpect(status().isOk());

        List<Booking> bookings = bookingRepository.findAll().stream()
                .filter(b -> b.getTrip().getId().equals(tripId))
                .toList();
        assertThat(bookings).hasSize(2);
        assertThat(bookings).allSatisfy(b -> {
            assertThat(b.getStatus()).isEqualTo(BookingStatus.HOLDING);
            assertThat(b.getContactPhone()).isEqualTo("0912345678");
        });
    }

    @Test
    void bookingWithGarbagePhoneAndBookedSeat_stillReturns400Not409() throws Exception {
        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "0912345678", null)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(seatA1, "abc", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void profilePhoneOnlyDashes_stillReturns400NotDataIntegrityError() throws Exception {
        mockMvc.perform(patch("/me/profile")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"phone\":\"---\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4))
                .andExpect(jsonPath("$.message").value("Số điện thoại phải có ít nhất 9 chữ số"));
    }

    private String bookingBody(UUID seatId, String contactPhone, String passengerPhone) {
        String passengerPhoneJson = passengerPhone == null ? "" : ",\"passengerPhone\":\"" + passengerPhone + "\"";
        return """
                {
                  "wsRequest": {
                    "tripId": "%s",
                    "contactName": "Khách P06",
                    "contactPhone": "%s",
                    "passengers": [
                      {"seatId":"%s","passengerName":"Hành khách P06"%s,"pickupAddress":"Bến xe A","dropoffAddress":"Bến xe B"}
                    ]
                  }
                }
                """.formatted(tripId, contactPhone, seatId, passengerPhoneJson);
    }

    private Area area(String code, String name) {
        Area area = new Area();
        area.setCode(code);
        area.setName(name);
        area.setAreaType("CITY");
        area.setStatus(AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(area);
    }

    private UserAccount saveUser(String email, String phone, String fullName) {
        UserAccount u = new UserAccount();
        u.setEmail(email);
        u.setPhone(phone);
        u.setFullName(fullName);
        u.setPasswordHash(passwordEncoder.encode("Password123!"));
        u.setAccountStatus(UserAccountStatus.ACTIVE);
        return userRepository.saveAndFlush(u);
    }

    private CompanyMember addMember(BusCompany company, UserAccount user, CompanyMemberRoleType role) {
        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setUser(user);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setJoinedAt(OffsetDateTime.now(ZoneOffset.UTC));
        member = companyMemberRepository.saveAndFlush(member);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(member, role));
        return member;
    }

    private String login(String identifier) throws Exception {
        MvcResult res = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"identifier\":\"" + identifier + "\",\"password\":\"Password123!\"}}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("wsResponse").path("accessToken").asString();
    }
}
