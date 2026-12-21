package com.example.vivuviet;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class Sprint2BookingDriverDashboardTests {

    @Autowired private WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AreaRepository areaRepository;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private SeatLayoutRepository seatLayoutRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void fullSprint2Flow_vehicleDriverBookingConcurrencyDispatchAndDashboard() throws Exception {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        String digits = (unique.replaceAll("[^0-9]", "5") + "5555555").substring(0, 7);

        // Setup base company + admin + customer + areas
        Area a1 = new Area();
        a1.setCode("S1-" + unique);
        a1.setName("HCM " + unique);
        a1.setAreaType("CITY");
        a1.setStatus(AreaStatus.ACTIVE);
        a1 = areaRepository.save(a1);

        Area a2 = new Area();
        a2.setCode("S2-" + unique);
        a2.setName("DL " + unique);
        a2.setAreaType("CITY");
        a2.setStatus(AreaStatus.ACTIVE);
        a2 = areaRepository.save(a2);

        BusCompany company = new BusCompany();
        company.setName("Sprint2 Bus " + unique);
        company.setSlug("sprint2-" + unique);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.save(company);

        UserAccount admin = new UserAccount();
        admin.setEmail("s2admin-" + unique + "@test.vn");
        admin.setPhone("094" + digits);
        admin.setFullName("Admin S2");
        admin.setPasswordHash(passwordEncoder.encode("Password123!"));
        admin.setAccountStatus(UserAccountStatus.ACTIVE);
        admin = userRepository.save(admin);

        CompanyMember cm = new CompanyMember();
        cm.setCompany(company);
        cm.setUser(admin);
        cm.setStatus(CompanyMemberStatus.ACTIVE);
        cm = companyMemberRepository.save(cm);
        companyMemberRoleRepository.save(new CompanyMemberRole(cm, CompanyMemberRoleType.COMPANY_ADMIN));

        UserAccount customer = new UserAccount();
        customer.setEmail("s2cust-" + unique + "@test.vn");
        customer.setPhone("095" + digits);
        customer.setFullName("Customer S2");
        customer.setPasswordHash(passwordEncoder.encode("Password123!"));
        customer.setAccountStatus(UserAccountStatus.ACTIVE);
        customer = userRepository.save(customer);

        String adminToken = login(admin.getEmail(), "Password123!");
        String customerToken = login(customer.getEmail(), "Password123!");

        // 1. Create Vehicle with inspectionExpiresOn -> auto creates INSPECTION document
        LocalDate inspectionExp = LocalDate.now().plusMonths(8);
        MvcResult vehRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/vehicles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "plateNumber": "51B-%s",
                                    "vehicleModel": "Limousine S2",
                                    "passengerCapacity": 4,
                                    "inspectionExpiresOn": "%s"
                                  }
                                }
                                """.formatted(unique.substring(0, 5), inspectionExp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.inspectionExpiresOn").value(inspectionExp.toString()))
                .andReturn();
        UUID vehicleId = UUID.fromString(objectMapper.readTree(vehRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        // Configure seats TWICE -> verify in-place update (only 1 SeatLayout for vehicle)
        String seatsJson = """
                {
                  "wsRequest": {
                    "layoutName": "Sơ đồ 4 chỗ",
                    "seats": [
                      {"seatCode": "A1", "rowNo": 1, "columnNo": 1},
                      {"seatCode": "A2", "rowNo": 1, "columnNo": 2},
                      {"seatCode": "B1", "rowNo": 2, "columnNo": 1},
                      {"seatCode": "B2", "rowNo": 2, "columnNo": 2}
                    ]
                  }
                }
                """;
        mockMvc.perform(put("/bus-companies/" + company.getId() + "/vehicles/" + vehicleId + "/seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seatsJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.totalSeats").value(4));
        mockMvc.perform(put("/bus-companies/" + company.getId() + "/vehicles/" + vehicleId + "/seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seatsJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.totalSeats").value(4));
        assertThat(seatLayoutRepository.findByVehicleId(vehicleId)).isPresent();

        // 2. Create Driver via Admin API -> login with temporaryPassword -> test 403 on license edit
        MvcResult drvRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/drivers")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "fullName": "Tài Xế S2",
                                    "phone": "096%s",
                                    "email": "s2drv-%s@test.vn",
                                    "employeeCode": "TX-S2",
                                    "licenseNumber": "GPLX-%s",
                                    "licenseClass": "D2",
                                    "licenseExpiresOn": "%s"
                                  }
                                }
                                """.formatted(digits, unique, unique, LocalDate.now().plusYears(3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.temporaryPassword").isNotEmpty())
                .andReturn();
        JsonNode drvNode = objectMapper.readTree(drvRes.getResponse().getContentAsString()).path("wsResponse");
        UUID driverUserId = UUID.fromString(drvNode.path("driver").path("driverId").asText());
        String driverTempPwd = drvNode.path("temporaryPassword").asText();
        String driverToken = login("s2drv-" + unique + "@test.vn", driverTempPwd);

        // Driver CANNOT edit licenseNumber (403)
        mockMvc.perform(patch("/me/driver-profile")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"licenseNumber\":\"HACK-999\"}}"))
                .andExpect(status().isForbidden());

        // Driver CAN edit employeeCode (200)
        mockMvc.perform(patch("/me/driver-profile")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"employeeCode\":\"TX-NEW\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.employeeCode").value("TX-NEW"));

        // 3. Create Route + Trip + Assign + Publish
        MvcResult routeRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "originAreaId": "%s",
                                    "destinationAreaId": "%s",
                                    "code": "S2R-%s",
                                    "name": "HCM - DL S2",
                                    "distanceKm": 310,
                                    "durationMinutes": 360,
                                    "baseFareAmount": 300000
                                  }
                                }
                                """.formatted(a1.getId(), a2.getId(), unique)))
                .andExpect(status().isOk())
                .andReturn();
        UUID routeId = UUID.fromString(objectMapper.readTree(routeRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        OffsetDateTime dep = OffsetDateTime.now(ZoneOffset.ofHours(7)).plusMinutes(45);
        MvcResult tripRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "routeId": "%s",
                                    "tripCode": "S2T-%s",
                                    "departureAt": "%s",
                                    "expectedArrivalAt": "%s",
                                    "driverWage": 500000
                                  }
                                }
                                """.formatted(routeId, unique, dep, dep.plusHours(6))))
                .andExpect(status().isOk())
                .andReturn();
        UUID tripId = UUID.fromString(objectMapper.readTree(tripRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        mockMvc.perform(put("/bus-companies/" + company.getId() + "/trips/" + tripId + "/assignment")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wsRequest":{"vehicleId":"%s","driverId":"%s"}}
                                """.formatted(vehicleId, driverUserId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + tripId + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Fetch seats
        MvcResult seatsRes = mockMvc.perform(get("/trips/" + tripId + "/seats"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode seatsArr = objectMapper.readTree(seatsRes.getResponse().getContentAsString()).path("wsResponse");
        UUID seat1 = UUID.fromString(seatsArr.get(0).path("id").asText());
        UUID seat2 = UUID.fromString(seatsArr.get(1).path("id").asText());

        // 4. Concurrency test: 2 threads simultaneously book seat1 -> 1 succeeds (200), 1 gets 409 Conflict
        String bookSeat1Body = """
                {
                  "wsRequest": {
                    "tripId": "%s",
                    "contactName": "Customer S2",
                    "contactPhone": "095%s",
                    "passengers": [
                      {
                        "seatId": "%s",
                        "passengerName": "Khách A1",
                        "pickupAddress": "Bến xe Miền Đông",
                        "dropoffAddress": "Bến xe Đà Lạt"
                      }
                    ]
                  }
                }
                """.formatted(tripId, digits, seat1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> task = () -> mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookSeat1Body))
                .andReturn().getResponse().getStatus();
        List<Future<Integer>> results = pool.invokeAll(List.of(task, task));
        pool.shutdown();
        List<Integer> statuses = List.of(results.get(0).get(), results.get(1).get());
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);

        // Book seat2 and confirm it
        MvcResult bkRes = mockMvc.perform(post("/me/bookings")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "tripId": "%s",
                                    "contactName": "Customer S2",
                                    "contactPhone": "095%s",
                                    "passengers": [
                                      {
                                        "seatId": "%s",
                                        "passengerName": "Khách A2",
                                        "pickupAddress": "Bến xe Miền Đông",
                                        "dropoffAddress": "Bến xe Đà Lạt"
                                      }
                                    ]
                                  }
                                }
                                """.formatted(tripId, digits, seat2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.quotedTotalAmount").value(300000))
                .andReturn();
        JsonNode bkNode = objectMapper.readTree(bkRes.getResponse().getContentAsString()).path("wsResponse");
        UUID bookingId = UUID.fromString(bkNode.path("id").asText());
        UUID ticketId = UUID.fromString(bkNode.path("tickets").get(0).path("id").asText());

        mockMvc.perform(post("/me/bookings/" + bookingId + "/confirm")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("CONFIRMED"));

        // Company bookings 1-API (page + statusCounts + statistics)
        mockMvc.perform(get("/bus-companies/" + company.getId() + "/bookings")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.statusCounts.BOOKED").value(1))
                .andExpect(jsonPath("$.wsResponse.statusCounts.HOLDING").value(1));

        // 5. Driver App flow: accept -> start -> pickup -> collect payment (idempotent + conflict) -> incident -> complete
        mockMvc.perform(post("/me/driver-trips/" + tripId + "/accept")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.assignmentStatus").value("ACCEPTED"));

        mockMvc.perform(patch("/me/driver-trips/" + tripId + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"IN_PROGRESS\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.tripStatus").value("IN_PROGRESS"));

        mockMvc.perform(patch("/me/driver-trips/" + tripId + "/passengers/" + ticketId + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"PICKED_UP\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.passengerTripStatus").value("PICKED_UP"));

        // TC-VAL-05 (D6/F-41): amount must equal fare (300,000đ) — 280,000đ is rejected with 409
        mockMvc.perform(post("/me/driver-trips/" + tripId + "/passengers/" + ticketId + "/collect-payment")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"collectedAmount\":280000}}"))
                .andExpect(status().isConflict());

        // Collect exact fare 300,000đ -> 200
        mockMvc.perform(post("/me/driver-trips/" + tripId + "/passengers/" + ticketId + "/collect-payment")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"collectedAmount\":300000}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.collectedAmount").value(300000));

        // Idempotent repeat with same amount -> 200
        mockMvc.perform(post("/me/driver-trips/" + tripId + "/passengers/" + ticketId + "/collect-payment")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"collectedAmount\":300000}}"))
                .andExpect(status().isOk());

        // Different amount -> 409 Conflict
        mockMvc.perform(post("/me/driver-trips/" + tripId + "/passengers/" + ticketId + "/collect-payment")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"collectedAmount\":280000}}"))
                .andExpect(status().isConflict());

        // Report incident (PASSENGER_NO_SHOW)
        mockMvc.perform(post("/me/driver-trips/" + tripId + "/incidents")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"type\":\"PASSENGER_NO_SHOW\",\"description\":\"Khách không nghe máy\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.type").value("PASSENGER_NO_SHOW"));

        // Driver vehicle 1-API
        mockMvc.perform(get("/me/driver-vehicle")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.vehicle.id").value(vehicleId.toString()))
                .andExpect(jsonPath("$.wsResponse.documents.length()").value(1));

        // 6. Dashboard Overview 1-API & Revenue Overview 1-API (collected == fare: no mismatch)
        LocalDate depDate = dep.toLocalDate();
        mockMvc.perform(get("/bus-companies/" + company.getId() + "/dashboard/overview")
                        .param("from", depDate.minusDays(1).toString())
                        .param("to", depDate.plusDays(1).toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.summary.totalTrips").value(1))
                .andExpect(jsonPath("$.wsResponse.summary.confirmedTickets").value(1))
                .andExpect(jsonPath("$.wsResponse.summary.actualCollected").value(300000))
                .andExpect(jsonPath("$.wsResponse.openIncidents.length()").value(1));

        mockMvc.perform(get("/bus-companies/" + company.getId() + "/reports/revenue/overview")
                        .param("from", depDate.minusDays(1).toString())
                        .param("to", depDate.plusDays(1).toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.reconciliation.mismatchedTrips").value(0))
                .andExpect(jsonPath("$.wsResponse.reconciliation.totals.difference").value(0));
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
