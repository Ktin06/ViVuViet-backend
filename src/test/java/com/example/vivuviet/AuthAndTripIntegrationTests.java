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
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutRepository;
import com.example.vivuviet.repository.vehicle.SeatLayoutSeatRepository;
import com.example.vivuviet.repository.vehicle.VehicleRepository;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthAndTripIntegrationTests {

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
    @Autowired private TripHistoryEventRepository tripHistoryEventRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void fullSprint1Flow_authRouteTripPublishAndObserverHistory() throws Exception {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        String digits = unique.replaceAll("[^0-9]", "1");
        while (digits.length() < 7) digits += "1";
        digits = digits.substring(0, 7);

        // 1. Register a customer
        String registerBody = """
                {
                  "wsRequest": {
                    "fullName": "Khách Test",
                    "email": "cust-%s@test.vn",
                    "phone": "098%s",
                    "password": "Password123!"
                  }
                }
                """.formatted(unique, digits);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.wsResponse.fullName").value("Khách Test"));

        MvcResult custLoginRes = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"identifier\":\"cust-" + unique + "@test.vn\",\"password\":\"Password123!\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.wsResponse.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.wsResponse.user.fullName").value("Khách Test"))
                .andReturn();

        JsonNode regJson = objectMapper.readTree(custLoginRes.getResponse().getContentAsString());
        String refreshToken = regJson.path("wsResponse").path("refreshToken").asText();
        String accessToken = regJson.path("wsResponse").path("accessToken").asText();

        // 2. Refresh rotation
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"refreshToken\":\"" + refreshToken + "\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.wsResponse.accessToken").isNotEmpty());

        // 3. Logout blacklists current access token
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        // 4. Setup company + admin + vehicle + driver + areas
        Area a1 = new Area();
        a1.setCode("T1-" + unique);
        a1.setName("Hà Nội " + unique);
        a1.setAreaType("CITY");
        a1.setStatus(AreaStatus.ACTIVE);
        a1 = areaRepository.save(a1);

        Area a2 = new Area();
        a2.setCode("T2-" + unique);
        a2.setName("Hải Phòng " + unique);
        a2.setAreaType("CITY");
        a2.setStatus(AreaStatus.ACTIVE);
        a2 = areaRepository.save(a2);

        BusCompany company = new BusCompany();
        company.setName("Nhà xe Test " + unique);
        company.setSlug("nha-xe-" + unique);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.save(company);

        UserAccount admin = new UserAccount();
        admin.setEmail("admin-" + unique + "@test.vn");
        admin.setPhone("091" + digits);
        admin.setFullName("Admin Test");
        admin.setPasswordHash(passwordEncoder.encode("Password123!"));
        admin.setAccountStatus(UserAccountStatus.ACTIVE);
        admin = userRepository.save(admin);

        CompanyMember adminMember = new CompanyMember();
        adminMember.setCompany(company);
        adminMember.setUser(admin);
        adminMember.setStatus(CompanyMemberStatus.ACTIVE);
        adminMember = companyMemberRepository.save(adminMember);
        companyMemberRoleRepository.save(new CompanyMemberRole(adminMember, CompanyMemberRoleType.COMPANY_ADMIN));

        UserAccount driverUser = new UserAccount();
        driverUser.setEmail("drv-" + unique + "@test.vn");
        driverUser.setPhone("092" + digits);
        driverUser.setFullName("Tài Xế Test");
        driverUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        driverUser.setAccountStatus(UserAccountStatus.ACTIVE);
        driverUser = userRepository.save(driverUser);

        CompanyMember drvMember = new CompanyMember();
        drvMember.setCompany(company);
        drvMember.setUser(driverUser);
        drvMember.setStatus(CompanyMemberStatus.ACTIVE);
        drvMember = companyMemberRepository.save(drvMember);
        companyMemberRoleRepository.save(new CompanyMemberRole(drvMember, CompanyMemberRoleType.DRIVER));

        DriverProfile dp = new DriverProfile();
        dp.setMembership(drvMember);
        dp.setEmployeeCode("TX-" + unique);
        dp.setLicenseNumber("LIC-" + unique);
        dp.setLicenseClass("D2");
        dp.setLicenseExpiresOn(LocalDate.now().plusYears(2));
        dp.setStatus(DriverProfileStatus.ACTIVE);
        driverProfileRepository.save(dp);

        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setPlateNormalized("29B-" + unique.substring(0, 5).toUpperCase());
        vehicle.setVehicleModel("Solati");
        vehicle.setPassengerCapacity(4);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle = vehicleRepository.save(vehicle);

        SeatLayout layout = new SeatLayout();
        layout.setVehicle(vehicle);
        layout.setName("Layout 4");
        layout = seatLayoutRepository.save(layout);

        for (int r = 1; r <= 2; r++) {
            for (int c = 1; c <= 2; c++) {
                SeatLayoutSeat s = new SeatLayoutSeat();
                s.setSeatLayout(layout);
                s.setSeatCode((r == 1 ? "A" : "B") + c);
                s.setRowNo(r);
                s.setColumnNo(c);
                seatLayoutSeatRepository.save(s);
            }
        }

        // 5. Login as admin (1-API returns user + companies)
        String loginBody = """
                {"wsRequest": {"identifier": "%s", "password": "Password123!"}}
                """.formatted(admin.getEmail());
        MvcResult loginRes = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.companies[0].companyId").value(company.getId().toString()))
                .andReturn();
        String adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("wsResponse").path("accessToken").asText();

        // 6. Create Route
        String createRouteBody = """
                {
                  "wsRequest": {
                    "originAreaId": "%s",
                    "destinationAreaId": "%s",
                    "code": "RT-%s",
                    "name": "HN - HP Test",
                    "distanceKm": 120,
                    "durationMinutes": 120,
                    "baseFareAmount": 200000
                  }
                }
                """.formatted(a1.getId(), a2.getId(), unique);
        MvcResult routeRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRouteBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.code").value(("RT-" + unique).toUpperCase()))
                .andReturn();
        String routeId = objectMapper.readTree(routeRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText();

        // 7. Create Trip (DRAFT) -> Assign Vehicle & Driver -> Publish (SCHEDULED + OPEN + seats snapshot + Observer history)
        OffsetDateTime dep = OffsetDateTime.now(ZoneOffset.ofHours(7)).plusDays(2).withHour(8).withMinute(0).withSecond(0).withNano(0);
        String createTripBody = """
                {
                  "wsRequest": {
                    "routeId": "%s",
                    "tripCode": "TR-%s",
                    "departureAt": "%s",
                    "expectedArrivalAt": "%s"
                  }
                }
                """.formatted(routeId, unique, dep.toString(), dep.plusHours(2).toString());
        MvcResult tripRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createTripBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("DRAFT"))
                .andExpect(jsonPath("$.wsResponse.baseFareAmount").value(200000))
                .andReturn();
        UUID tripId = UUID.fromString(objectMapper.readTree(tripRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        String assignBody = """
                {
                  "wsRequest": {
                    "vehicleId": "%s",
                    "driverId": "%s"
                  }
                }
                """.formatted(vehicle.getId(), driverUser.getId());
        mockMvc.perform(put("/bus-companies/" + company.getId() + "/trips/" + tripId + "/assignment")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.vehicleId").value(vehicle.getId().toString()))
                .andExpect(jsonPath("$.wsResponse.driverId").value(driverUser.getId().toString()));

        mockMvc.perform(post("/bus-companies/" + company.getId() + "/trips/" + tripId + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.wsResponse.salesStatus").value("OPEN"))
                .andExpect(jsonPath("$.wsResponse.seatSummary.totalSeats").value(4));

        // 8. Public search & Observer audit log verification
        mockMvc.perform(get("/trips")
                        .param("originAreaId", a1.getId().toString())
                        .param("destinationAreaId", a2.getId().toString())
                        .param("departureDate", dep.toLocalDate().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse[0].id").value(tripId.toString()));

        mockMvc.perform(get("/trips/" + tripId + "?includeSeats=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.seats.length()").value(4))
                .andExpect(jsonPath("$.wsResponse.seats[0].deck").value(1));

        assertThat(tripHistoryEventRepository.findAllByTripIdOrderByOccurredAtAsc(tripId))
                .isNotEmpty()
                .anyMatch(ev -> ev.getEventType() == TripHistoryEventType.PUBLISHED);
    }
}
