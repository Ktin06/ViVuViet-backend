package com.example.vivuviet;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.vehicle.SeatLayout;
import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import com.example.vivuviet.entity.vehicle.Vehicle;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
import com.example.vivuviet.security.JwtService;
import com.example.vivuviet.util.Enums.*;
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

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TripBookingEdgeIntegrationTests {

    @Autowired private WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AreaRepository areaRepository;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private DriverProfileRepository driverProfileRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private SeatLayoutRepository seatLayoutRepository;
    @Autowired private SeatLayoutSeatRepository seatLayoutSeatRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void routeVehicleProfileAndBookingEdgeValidations() throws Exception {
        String u = UUID.randomUUID().toString().substring(0, 8);
        String digits = (u.replaceAll("[^0-9]", "6") + "6666666").substring(0, 7);

        Area a1 = saveArea("E1-" + u, "Hà Nội");
        Area a2 = saveArea("E2-" + u, "Đà Nẵng");

        BusCompany company = new BusCompany();
        company.setName("Edge Bus " + u);
        company.setSlug("edge-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        UserAccount admin = saveUser("edge-adm-" + u + "@test.vn", "095" + digits, "Edge Admin");
        CompanyMember cm = new CompanyMember();
        cm.setCompany(company);
        cm.setUser(admin);
        cm.setStatus(CompanyMemberStatus.ACTIVE);
        cm = companyMemberRepository.saveAndFlush(cm);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(cm, CompanyMemberRoleType.COMPANY_ADMIN));

        UserAccount customer = saveUser("edge-cus-" + u + "@test.vn", "096" + digits, "Edge Customer");

        String adminToken = login(admin.getEmail(), "Password123!");
        String custToken = login(customer.getEmail(), "Password123!");

        // BUG-007: blank route name or non-positive distanceKm -> 400
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "originAreaId": "%s",
                                    "destinationAreaId": "%s",
                                    "code": "ER-%s",
                                    "name": "   ",
                                    "distanceKm": 100,
                                    "durationMinutes": 120,
                                    "baseFareAmount": 200000
                                  }
                                }
                                """.formatted(a1.getId(), a2.getId(), u)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/bus-companies/" + company.getId() + "/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "originAreaId": "%s",
                                    "destinationAreaId": "%s",
                                    "code": "ER-%s",
                                    "name": "HN - DN",
                                    "distanceKm": 0,
                                    "durationMinutes": 120,
                                    "baseFareAmount": 200000
                                  }
                                }
                                """.formatted(a1.getId(), a2.getId(), u)))
                .andExpect(status().isBadRequest());

        // BUG-008: vehicle capacity <= 0 or blank plate -> 400
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/vehicles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wsRequest":{"plateNumber":"   ","vehicleModel":"Thaco","passengerCapacity":30}}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/bus-companies/" + company.getId() + "/vehicles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wsRequest":{"plateNumber":"29B-%s","vehicleModel":"Thaco","passengerCapacity":0}}
                                """.formatted(digits.substring(0, 5))))
                .andExpect(status().isBadRequest());

        // BUG-009: /me/profile rejects invalid phone / email -> 400, accepts valid update -> 200
        mockMvc.perform(patch("/me/profile")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"phone\":\"abc\"}}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/me/profile")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"email\":\"not-an-email\"}}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/me/profile")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"fullName\":\"Khach Hop Le\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.fullName").value("Khach Hop Le"));

        // Duplicate seat in single booking request -> 400
        UUID fakeTripId = UUID.randomUUID();
        UUID dupSeatId = UUID.randomUUID();
        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "tripId": "%s",
                                    "contactName": "Khach A",
                                    "contactPhone": "096%s",
                                    "passengers": [
                                      {"seatId":"%s","passengerName":"P1","pickupAddress":"A","dropoffAddress":"B"},
                                      {"seatId":"%s","passengerName":"P2","pickupAddress":"A","dropoffAddress":"B"}
                                    ]
                                  }
                                }
                                """.formatted(fakeTripId, digits, dupSeatId, dupSeatId)))
                .andExpect(status().isBadRequest());

        // Non-existent / closed trip booking -> 404
        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "tripId": "%s",
                                    "contactName": "Khach A",
                                    "contactPhone": "096%s",
                                    "passengers": [
                                      {"seatId":"%s","passengerName":"P1","pickupAddress":"A","dropoffAddress":"B"}
                                    ]
                                  }
                                }
                                """.formatted(fakeTripId, digits, dupSeatId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void qaAudit14FailedCases_endToEndRegression() throws Exception {
        String u = UUID.randomUUID().toString().substring(0, 8);
        String digits = (u.replaceAll("[^0-9]", "7") + "7777777").substring(0, 7);

        Area origin = saveArea("QA1-" + u, "Hà Nội QA");
        Area dest = saveArea("QA2-" + u, "Hải Phòng QA");

        BusCompany company = new BusCompany();
        company.setName("QA Bus " + u);
        company.setSlug("qa-bus-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        UserAccount admin = saveUser("qa-adm-" + u + "@test.vn", "091" + digits, "QA Admin");
        CompanyMember adminMember = new CompanyMember();
        adminMember.setCompany(company);
        adminMember.setUser(admin);
        adminMember.setStatus(CompanyMemberStatus.ACTIVE);
        adminMember = companyMemberRepository.saveAndFlush(adminMember);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(adminMember, CompanyMemberRoleType.COMPANY_ADMIN));

        UserAccount driverUser = saveUser("qa-drv-" + u + "@test.vn", "092" + digits, "QA Driver");
        CompanyMember drvMember = new CompanyMember();
        drvMember.setCompany(company);
        drvMember.setUser(driverUser);
        drvMember.setStatus(CompanyMemberStatus.ACTIVE);
        drvMember = companyMemberRepository.saveAndFlush(drvMember);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(drvMember, CompanyMemberRoleType.DRIVER));

        DriverProfile dp = new DriverProfile();
        dp.setMembership(drvMember);
        dp.setEmployeeCode("TX-QA-" + u);
        dp.setLicenseNumber("LIC-QA-" + u);
        dp.setLicenseClass("D2");
        dp.setLicenseExpiresOn(LocalDate.now().plusYears(3));
        dp.setStatus(DriverProfileStatus.ACTIVE);
        driverProfileRepository.saveAndFlush(dp);

        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("29QA" + digits.substring(0, 5));
        vehicle.setVehicleModel("Limousine 4");
        vehicle.setPassengerCapacity(4);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.saveAndFlush(vehicle);

        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("QA 4 Seats");
        layout = seatLayoutRepository.saveAndFlush(layout);
        for (int r = 1; r <= 2; r++) {
            for (int c = 1; c <= 2; c++) {
                SeatLayoutSeat s = new SeatLayoutSeat();
                s.setSeatLayout(layout);
                s.setSeatCode((r == 1 ? "A" : "B") + c);
                s.setRowNo(r);
                s.setColumnNo(c);
                seatLayoutSeatRepository.saveAndFlush(s);
            }
        }

        UserAccount customer = saveUser("qa-cus-" + u + "@test.vn", "093" + digits, "QA Customer");

        String adminToken = login(admin.getEmail(), "Password123!");
        String driverToken = login(driverUser.getEmail(), "Password123!");
        String custToken = login(customer.getEmail(), "Password123!");

        // TC-VAL-07: missing query params -> 400, unknown URL -> 404, wrong HTTP method -> 405
        mockMvc.perform(get("/trips")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api-khong-ton-tai/" + u)
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/areas")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed());

        // TC-SEC-06: forged JWT signed with public compose.yaml placeholder secret -> 401
        String forgedAdminToken = forgeHs256Jwt(
                admin.getId(), "change-this-to-a-strong-secret-at-least-32-characters");
        mockMvc.perform(get("/bus-companies/" + company.getId() + "/reports/revenue/overview")
                        .header("Authorization", "Bearer " + forgedAdminToken))
                .andExpect(status().isUnauthorized());

        // Create Route (fare 220,000)
        MvcResult routeRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "originAreaId": "%s",
                                    "destinationAreaId": "%s",
                                    "code": "QAR-%s",
                                    "name": "HN - HP QA",
                                    "distanceKm": 120,
                                    "durationMinutes": 120,
                                    "baseFareAmount": 220000
                                  }
                                }
                                """.formatted(origin.getId(), dest.getId(), u)))
                .andExpect(status().isOk())
                .andReturn();
        UUID routeId = UUID.fromString(objectMapper.readTree(routeRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        // TC-VAL-06: Admin cancel DRAFT trip without body / blank reason / missing reason -> 400 all 3
        OffsetDateTime baseDep = OffsetDateTime.now(ZoneOffset.ofHours(7)).plusDays(3).withHour(8).withMinute(0).withSecond(0).withNano(0);
        UUID draftCancelTripId = createDraftTrip(company.getId(), adminToken, routeId, "QAD-" + u, baseDep, baseDep.plusHours(2), 400000L);
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + draftCancelTripId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + draftCancelTripId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"reason\":\"\"}}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + draftCancelTripId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{}}"))
                .andExpect(status().isBadRequest());

        // TC-OVL-02: Two overlapping DRAFT trips assigned same vehicle+driver -> publish A (200), publish B (409)
        OffsetDateTime ovlAStart = baseDep.plusDays(1);
        OffsetDateTime ovlBStart = ovlAStart.plusMinutes(30);
        UUID tripOvlA = createDraftTrip(company.getId(), adminToken, routeId, "OVLA-" + u, ovlAStart, ovlAStart.plusHours(2), 400000L);
        UUID tripOvlB = createDraftTrip(company.getId(), adminToken, routeId, "OVLB-" + u, ovlBStart, ovlBStart.plusHours(2), 400000L);
        assignTrip(company.getId(), adminToken, tripOvlA, vehicle.getId(), driverUser.getId());
        assignTrip(company.getId(), adminToken, tripOvlB, vehicle.getId(), driverUser.getId());
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + tripOvlA + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + tripOvlB + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // TC-OVL-03: Assigned DRAFT trip at non-overlapping time -> PATCH departureAt into overlap with SCHEDULED tripOvlA -> 409
        OffsetDateTime ovlCStart = ovlAStart.plusHours(5);
        UUID tripOvlC = createDraftTrip(company.getId(), adminToken, routeId, "OVLC-" + u, ovlCStart, ovlCStart.plusHours(2), 400000L);
        assignTrip(company.getId(), adminToken, tripOvlC, vehicle.getId(), driverUser.getId());
        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + tripOvlC)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"departureAt\":\"" + ovlAStart.plusMinutes(15) + "\"}}"))
                .andExpect(status().isConflict());

        // TC-SEC-05: Public GET /trips/{id} must NOT expose driverWage
        mockMvc.perform(get("/trips/" + tripOvlA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.driverWage").doesNotExist());

        // Fetch seats on tripOvlA for booking tests (TC-VAL-03, TC-VAL-09, TC-CAN-06, TC-CAN-02, TC-CAN-07)
        JsonNode seatsA = objectMapper.readTree(mockMvc.perform(get("/trips/" + tripOvlA + "/seats"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("wsResponse");
        UUID seatA1 = UUID.fromString(seatsA.get(0).path("id").asText());
        UUID seatA2 = UUID.fromString(seatsA.get(1).path("id").asText());

        // TC-VAL-03: contactPhone = "---" -> 400 Bad Request (not 409)
        mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "tripId": "%s",
                                    "contactName": "Khach QA",
                                    "contactPhone": "---",
                                    "passengers": [
                                      {"seatId":"%s","passengerName":"P1","pickupAddress":"A","dropoffAddress":"B"}
                                    ]
                                  }
                                }
                                """.formatted(tripOvlA, seatA1)))
                .andExpect(status().isBadRequest());

        // Book 2 seats (A1 & A2) and confirm
        MvcResult bookRes = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "tripId": "%s",
                                    "contactName": "Khach QA",
                                    "contactPhone": "093%s",
                                    "passengers": [
                                      {"seatId":"%s","passengerName":"P1","pickupAddress":"A","dropoffAddress":"B"},
                                      {"seatId":"%s","passengerName":"P2","pickupAddress":"A","dropoffAddress":"B"}
                                    ]
                                  }
                                }
                                """.formatted(tripOvlA, digits, seatA1, seatA2)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode bookNode = objectMapper.readTree(bookRes.getResponse().getContentAsString()).path("wsResponse");
        UUID bookingAId = UUID.fromString(bookNode.path("id").asText());
        UUID ticketA1Id = UUID.fromString(bookNode.path("tickets").get(0).path("id").asText());

        mockMvc.perform(post("/me/bookings/" + bookingAId + "/confirm")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk());

        // TC-VAL-09: Idempotent publish on SCHEDULED trip with 2 booked seats returns availableSeats = 2
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + tripOvlA + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.availableSeats").value(2))
                .andExpect(jsonPath("$.wsResponse.seatSummary.availableSeats").value(2));

        // TC-CAN-06: Customer cancel with 501-char reason -> 400 Bad Request
        String reason501 = "r".repeat(501);
        mockMvc.perform(post("/me/bookings/" + bookingAId + "/cancel")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"reason\":\"" + reason501 + "\"}}"))
                .andExpect(status().isBadRequest());

        // TC-CAN-02: Driver collects 220,000 on ticketA1 -> Customer self-cancel is blocked with 409
        mockMvc.perform(post("/me/driver-trips/" + tripOvlA + "/passengers/" + ticketA1Id + "/collect-payment")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"collectedAmount\":220000}}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/me/bookings/" + bookingAId + "/cancel")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"reason\":\"Đổi ý sau khi đóng tiền\"}}"))
                .andExpect(status().isConflict());

        // TC-CAN-07 (& TC-SEC-06 cancelledBy privacy): Admin cancels entire tripOvlA -> revenue report still shows 220,000 collected
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + tripOvlA + "/cancel")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"reason\":\"Xe bảo dưỡng đột xuất\"}}"))
                .andExpect(status().isOk());

        // Customer viewing cancelled booking must NOT see internal admin UUID in cancelledBy
        mockMvc.perform(get("/me/bookings/" + bookingAId)
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("CANCELLED"))
                .andExpect(jsonPath("$.wsResponse.cancelledBy").doesNotExist());

        LocalDate ovlADate = ovlAStart.toLocalDate();
        mockMvc.perform(get("/bus-companies/" + company.getId() + "/reports/revenue/overview")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", ovlADate.toString())
                        .param("to", ovlADate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.report.analytics.collectedRevenue").value(220000))
                .andExpect(jsonPath("$.wsResponse.reconciliation.totals.expectedRevenue").value(0))
                .andExpect(jsonPath("$.wsResponse.reconciliation.totals.collectedRevenue").value(220000))
                .andExpect(jsonPath("$.wsResponse.reconciliation.totals.difference").value(220000));

        // Active trip near departure for TC-VAL-10, TC-CAN-04, TC-CAN-03
        OffsetDateTime liveDep = OffsetDateTime.now(ZoneOffset.ofHours(7)).plusMinutes(45);
        UUID liveTripId = createDraftTrip(company.getId(), adminToken, routeId, "LIVE-" + u, liveDep, liveDep.plusHours(2), 400000L);
        assignTrip(company.getId(), adminToken, liveTripId, vehicle.getId(), driverUser.getId());
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + liveTripId + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        JsonNode liveSeats = objectMapper.readTree(mockMvc.perform(get("/trips/" + liveTripId + "/seats"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("wsResponse");
        UUID liveSeat1 = UUID.fromString(liveSeats.get(0).path("id").asText());
        UUID liveSeat2 = UUID.fromString(liveSeats.get(1).path("id").asText());

        // Booking 1: CONFIRMED; Booking 2: HOLDING (unconfirmed before departure)
        JsonNode confBook = createSingleBooking(custToken, liveTripId, liveSeat1, "093" + digits);
        UUID confBookingId = UUID.fromString(confBook.path("id").asText());
        UUID confTicketId = UUID.fromString(confBook.path("tickets").get(0).path("id").asText());
        mockMvc.perform(post("/me/bookings/" + confBookingId + "/confirm")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk());

        JsonNode holdBook = createSingleBooking(custToken, liveTripId, liveSeat2, "093" + digits);
        UUID holdBookingId = UUID.fromString(holdBook.path("id").asText());

        // Driver accepts and departs (IN_PROGRESS)
        mockMvc.perform(post("/me/driver-trips/" + liveTripId + "/accept")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/me/driver-trips/" + liveTripId + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"IN_PROGRESS\"}}"))
                .andExpect(status().isOk());

        // TC-VAL-10: Confirming HOLDING booking after bus departed (IN_PROGRESS) -> 409 Conflict
        mockMvc.perform(post("/me/bookings/" + holdBookingId + "/confirm")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isConflict());

        // Driver picks up passenger & collects payment
        mockMvc.perform(patch("/me/driver-trips/" + liveTripId + "/passengers/" + confTicketId + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"PICKED_UP\"}}"))
                .andExpect(status().isOk());

        // TC-CAN-04: Customer cancelling while on board (IN_PROGRESS + PICKED_UP) -> 409 Conflict
        mockMvc.perform(post("/me/bookings/" + confBookingId + "/cancel")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isConflict());

        // Driver collects 220,000, drops off passenger, completes trip
        mockMvc.perform(post("/me/driver-trips/" + liveTripId + "/passengers/" + confTicketId + "/collect-payment")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"collectedAmount\":220000}}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/me/driver-trips/" + liveTripId + "/passengers/" + confTicketId + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"DROPPED_OFF\"}}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/me/driver-trips/" + liveTripId + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"COMPLETED\"}}"))
                .andExpect(status().isOk());

        // TC-CAN-03: Customer cancelling after trip COMPLETED -> 409 Conflict; revenue remains 220,000
        mockMvc.perform(post("/me/bookings/" + confBookingId + "/cancel")
                        .header("Authorization", "Bearer " + custToken))
                .andExpect(status().isConflict());
    }

    private UUID createDraftTrip(
            UUID companyId, String adminToken, UUID routeId, String code,
            OffsetDateTime dep, OffsetDateTime arr, long wage) throws Exception {
        MvcResult res = mockMvc.perform(post("/bus-companies/" + companyId + "/trips")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "routeId": "%s",
                                    "tripCode": "%s",
                                    "departureAt": "%s",
                                    "expectedArrivalAt": "%s",
                                    "driverWage": %d
                                  }
                                }
                                """.formatted(routeId, code, dep, arr, wage)))
                .andExpect(status().isOk())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());
    }

    private void assignTrip(UUID companyId, String adminToken, UUID tripId, UUID vehicleId, UUID driverUserId) throws Exception {
        mockMvc.perform(put("/bus-companies/" + companyId + "/trips/" + tripId + "/assignment")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"vehicleId\":\"" + vehicleId + "\",\"driverId\":\"" + driverUserId + "\"}}"))
                .andExpect(status().isOk());
    }

    private JsonNode createSingleBooking(String custToken, UUID tripId, UUID seatId, String phone) throws Exception {
        MvcResult res = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "tripId": "%s",
                                    "contactName": "Khach Live",
                                    "contactPhone": "%s",
                                    "passengers": [
                                      {"seatId":"%s","passengerName":"Pax","pickupAddress":"Diem A","dropoffAddress":"Diem B"}
                                    ]
                                  }
                                }
                                """.formatted(tripId, phone, seatId)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("wsResponse");
    }

    private static String forgeHs256Jwt(UUID userId, String rawSecret) throws Exception {
        var enc = java.util.Base64.getUrlEncoder().withoutPadding();
        String header = enc.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        long exp = java.time.Instant.now().getEpochSecond() + 3600;
        String payload = enc.encodeToString(
                ("{\"sub\":\"" + userId + "\",\"exp\":" + exp + "}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String input = header + "." + payload;
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(rawSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = enc.encodeToString(mac.doFinal(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        return input + "." + sig;
    }

    private Area saveArea(String code, String name) {
        Area a = new Area();
        a.setCode(code);
        a.setName(name);
        a.setAreaType("CITY");
        a.setStatus(AreaStatus.ACTIVE);
        return areaRepository.saveAndFlush(a);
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

    private String login(String identifier, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("wsResponse").path("accessToken").asText();
    }
}
