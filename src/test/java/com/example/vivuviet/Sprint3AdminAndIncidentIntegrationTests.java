package com.example.vivuviet;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripIncidentRepository;
import com.example.vivuviet.repository.trip.TripRepository;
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

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class Sprint3AdminAndIncidentIntegrationTests {

    @Autowired private WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private RouteRepository routeRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripIncidentRepository tripIncidentRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void sprint3_adminCrudAntiLockoutAccountStatsAndIncidentLifecycle() throws Exception {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        String digits = (unique.replaceAll("[^0-9]", "7") + "7777777").substring(0, 7);

        BusCompany company = new BusCompany();
        company.setName("Sprint3 Co " + unique);
        company.setSlug("s3-" + unique);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.save(company);

        UserAccount admin1 = new UserAccount();
        admin1.setEmail("s3admin1-" + unique + "@test.vn");
        admin1.setPhone("093" + digits);
        admin1.setFullName("Admin Một");
        admin1.setPasswordHash(passwordEncoder.encode("Password123!"));
        admin1.setAccountStatus(UserAccountStatus.ACTIVE);
        admin1 = userRepository.save(admin1);

        CompanyMember cm1 = new CompanyMember();
        cm1.setCompany(company);
        cm1.setUser(admin1);
        cm1.setStatus(CompanyMemberStatus.ACTIVE);
        cm1 = companyMemberRepository.save(cm1);
        companyMemberRoleRepository.save(new CompanyMemberRole(cm1, CompanyMemberRoleType.COMPANY_ADMIN));

        String admin1Token = login(admin1.getEmail(), "Password123!");

        // 1. Anti-lockout: admin1 CANNOT lock themselves -> 409
        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/admins/" + admin1.getId() + "/status")
                        .header("Authorization", "Bearer " + admin1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"SUSPENDED\"}}"))
                .andExpect(status().isConflict());

        // 2. Create Admin 2 -> returns temporaryPassword -> login works
        MvcResult createAdminRes = mockMvc.perform(post("/bus-companies/" + company.getId() + "/admins")
                        .header("Authorization", "Bearer " + admin1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "fullName": "Điều hành Trần Hùng",
                                    "email": "s3admin2-%s@test.vn",
                                    "phone": "097%s"
                                  }
                                }
                                """.formatted(unique, digits)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.temporaryPassword").isNotEmpty())
                .andReturn();
        JsonNode admin2Node = objectMapper.readTree(createAdminRes.getResponse().getContentAsString()).path("wsResponse");
        UUID admin2Id = UUID.fromString(admin2Node.path("admin").path("adminId").asText());
        String tempPwd = admin2Node.path("temporaryPassword").asText();

        // Login Admin 2 & grab refresh token
        MvcResult admin2Login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"identifier\":\"s3admin2-" + unique + "@test.vn\",\"password\":\"" + tempPwd + "\"}}"))
                .andExpect(status().isOk())
                .andReturn();
        String admin2Refresh = objectMapper.readTree(admin2Login.getResponse().getContentAsString())
                .path("wsResponse").path("refreshToken").asText();

        // 3. Reset password for Admin 2 -> revokes old refresh token (401)
        mockMvc.perform(post("/bus-companies/" + company.getId() + "/admins/" + admin2Id + "/reset-password")
                        .header("Authorization", "Bearer " + admin1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"note\":\"Reset test\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.temporaryPassword").isNotEmpty());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"refreshToken\":\"" + admin2Refresh + "\"}}"))
                .andExpect(status().isUnauthorized());

        // 4. List Admins (1-API with summary) + Dashboard accountStats
        mockMvc.perform(get("/bus-companies/" + company.getId() + "/admins")
                        .header("Authorization", "Bearer " + admin1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.summary.total").value(2))
                .andExpect(jsonPath("$.wsResponse.summary.active").value(2));

        mockMvc.perform(get("/bus-companies/" + company.getId() + "/dashboard/overview")
                        .header("Authorization", "Bearer " + admin1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.accountStats.totalAdmins").value(2))
                .andExpect(jsonPath("$.wsResponse.accountStats.activeAdmins").value(2));

        // 5. Incident lifecycle: seed a Trip + OPEN Incident -> verify embedded in GET /trips -> start -> resolve
        Area a1 = new Area();
        a1.setCode("I1-" + unique);
        a1.setName("HN " + unique);
        a1.setAreaType("CITY");
        a1.setStatus(AreaStatus.ACTIVE);
        a1 = areaRepository.save(a1);

        Area a2 = new Area();
        a2.setCode("I2-" + unique);
        a2.setName("HP " + unique);
        a2.setAreaType("CITY");
        a2.setStatus(AreaStatus.ACTIVE);
        a2 = areaRepository.save(a2);

        Route route = new Route();
        route.setCompany(company);
        route.setCode("IR-" + unique);
        route.setName("HN - HP");
        route.setOriginArea(a1);
        route.setDestinationArea(a2);
        route.setDistanceKm(BigDecimal.valueOf(120));
        route.setDurationMinutes(120);
        route.setBaseFareAmount(200_000L);
        route.setStatus(RouteStatus.ACTIVE);
        route = routeRepository.save(route);

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.ofHours(7));
        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode("INC-T-" + unique);
        trip.setFareAmount(200_000L);
        trip.setDepartureAt(now.minusMinutes(30));
        trip.setExpectedArrivalAt(now.plusMinutes(90));
        trip.setBookingCutoffAt(now.minusHours(1));
        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setSalesStatus(TripSalesStatus.CLOSED);
        trip = tripRepository.save(trip);

        TripIncident incident = new TripIncident();
        incident.setTrip(trip);
        incident.setReportedBy(admin1);
        incident.setIncidentType(IncidentType.VEHICLE_BREAKDOWN);
        incident.setDescription("Nổ lốp tại km 22");
        incident.setStatus(IncidentStatus.OPEN);
        incident.setOpenedAt(now.minusMinutes(10));
        incident = tripIncidentRepository.save(incident);

        // Verify GET /trips embeds activeIncident
        mockMvc.perform(get("/bus-companies/" + company.getId() + "/trips")
                        .header("Authorization", "Bearer " + admin1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse[0].activeIncident.id").value(incident.getId().toString()))
                .andExpect(jsonPath("$.wsResponse[0].activeIncident.status").value("OPEN"));

        // Start handling (OPEN -> IN_PROGRESS)
        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incident.getId() + "/start")
                        .header("Authorization", "Bearer " + admin1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "assignedToUserId": "%s",
                                    "plannedAction": "Điều xe dự phòng",
                                    "handlingNote": "Đã gọi xe gần nhất"
                                  }
                                }
                                """.formatted(admin2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.wsResponse.assignedToName").value("Điều hành Trần Hùng"));

        // Resolve (IN_PROGRESS -> RESOLVED)
        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incident.getId() + "/resolve")
                        .header("Authorization", "Bearer " + admin1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "wsRequest": {
                                    "actualAction": "Thay lốp tại chỗ",
                                    "resolutionNote": "Xe tiếp tục chạy an toàn sau 20 phút"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("RESOLVED"))
                .andExpect(jsonPath("$.wsResponse.resolvedAt").isNotEmpty());

        // Repeat resolve -> 409 Conflict
        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incident.getId() + "/resolve")
                        .header("Authorization", "Bearer " + admin1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wsRequest":{"actualAction":"X","resolutionNote":"Y"}}
                                """))
                .andExpect(status().isConflict());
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
