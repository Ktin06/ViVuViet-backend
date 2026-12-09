package com.example.vivuviet;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripDriverAssignment;
import com.example.vivuviet.entity.trip.TripIncident;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
import com.example.vivuviet.repository.route.AreaRepository;
import com.example.vivuviet.repository.route.RouteRepository;
import com.example.vivuviet.repository.trip.TripDriverAssignmentRepository;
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
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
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
class DriverIncidentLifecycleIntegrationTests {

    @Autowired private WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private DriverProfileRepository driverProfileRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private RouteRepository routeRepository;
    @Autowired private TripRepository tripRepository;
    @Autowired private TripDriverAssignmentRepository driverAssignmentRepository;
    @Autowired private TripIncidentRepository tripIncidentRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void driverPreparationCompletionAndIncidentValidationLifecycle() throws Exception {
        String u = UUID.randomUUID().toString().substring(0, 8);
        String digits = (u.replaceAll("[^0-9]", "8") + "8888888").substring(0, 7);

        BusCompany company = new BusCompany();
        company.setName("DrvInc Co " + u);
        company.setSlug("drvinc-" + u);
        company.setTimezone("Asia/Ho_Chi_Minh");
        company.setStatus(BusCompanyStatus.ACTIVE);
        company = busCompanyRepository.saveAndFlush(company);

        UserAccount admin = saveUser("di-adm-" + u + "@test.vn", "093" + digits, "Admin DI");
        UserAccount driver = saveUser("di-drv-" + u + "@test.vn", "094" + digits, "Driver DI");

        CompanyMember cmAdm = saveMember(company, admin, CompanyMemberRoleType.COMPANY_ADMIN);
        CompanyMember cmDrv = saveMember(company, driver, CompanyMemberRoleType.DRIVER);

        DriverProfile dp = new DriverProfile();
        dp.setMembership(cmDrv);
        dp.setEmployeeCode("DI-" + u);
        dp.setLicenseNumber("GPLX-DI-" + u);
        dp.setLicenseClass(LicenseClass.D2.name());
        dp.setLicenseExpiresOn(LocalDate.now().plusYears(3));
        dp.setStatus(DriverProfileStatus.ACTIVE);
        dp = driverProfileRepository.saveAndFlush(dp);

        Area a1 = saveArea("DIA1-" + u, "Hà Nội");
        Area a2 = saveArea("DIA2-" + u, "Ninh Bình");

        Route route = new Route();
        route.setCompany(company);
        route.setCode("DIR-" + u);
        route.setName("HN - NB");
        route.setOriginArea(a1);
        route.setDestinationArea(a2);
        route.setDistanceKm(BigDecimal.valueOf(95));
        route.setDurationMinutes(90);
        route.setBaseFareAmount(150_000L);
        route.setStatus(RouteStatus.ACTIVE);
        route = routeRepository.saveAndFlush(route);

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.ofHours(7));
        Trip trip = new Trip();
        trip.setRoute(route);
        trip.setTripCode("DIT-" + u);
        trip.setFareAmount(150_000L);
        trip.setDepartureAt(now.plusMinutes(20));
        trip.setExpectedArrivalAt(now.plusMinutes(110));
        trip.setBookingCutoffAt(now.minusMinutes(10));
        trip.setStatus(TripStatus.SCHEDULED);
        trip.setSalesStatus(TripSalesStatus.OPEN);
        trip = tripRepository.saveAndFlush(trip);

        TripDriverAssignment assignment = new TripDriverAssignment();
        assignment.setTrip(trip);
        assignment.setDriverProfile(dp);
        assignment.setDutyRole(DriverDutyRole.PRIMARY);
        assignment.setAssignmentStatus(DriverAssignmentStatus.ASSIGNED);
        assignment.setAssignedBy(admin);
        assignment.setAssignedAt(now.minusHours(1));
        driverAssignmentRepository.saveAndFlush(assignment);

        String adminToken = login(admin.getEmail(), "Password123!");
        String driverToken = login(driver.getEmail(), "Password123!");

        // BUG-011: driver-trips with from > to returns 400 Bad Request
        mockMvc.perform(get("/me/driver-trips")
                        .param("from", "2026-12-10")
                        .param("to", "2026-12-01")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isBadRequest());

        // Driver accepts -> PREPARING -> ARRIVED -> IN_PROGRESS -> COMPLETED
        mockMvc.perform(post("/me/driver-trips/" + trip.getId() + "/accept")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.assignmentStatus").value("ACCEPTED"));

        mockMvc.perform(patch("/me/driver-trips/" + trip.getId() + "/assignment-status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"PREPARING\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.assignmentStatus").value("PREPARING"));

        mockMvc.perform(patch("/me/driver-trips/" + trip.getId() + "/assignment-status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"ARRIVED\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.assignmentStatus").value("ARRIVED"));

        mockMvc.perform(patch("/me/driver-trips/" + trip.getId() + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"IN_PROGRESS\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.tripStatus").value("IN_PROGRESS"));

        // Report incident and test BUG-010 (blank plannedAction/actualAction -> 400)
        MvcResult incRes = mockMvc.perform(post("/me/driver-trips/" + trip.getId() + "/incidents")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"type\":\"TRAFFIC\",\"description\":\"Kẹt xe cao tốc\"}}"))
                .andExpect(status().isOk())
                .andReturn();
        UUID incId = UUID.fromString(objectMapper.readTree(incRes.getResponse().getContentAsString())
                .path("wsResponse").path("id").asText());

        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incId + "/start")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"assignedToUserId\":\"" + admin.getId() + "\",\"plannedAction\":\"   \"}}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incId + "/start")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"assignedToUserId\":\"" + admin.getId() + "\",\"plannedAction\":\"Đổi lộ trình quốc lộ 1A\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incId + "/resolve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"actualAction\":\"   \",\"resolutionNote\":\"OK\"}}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/bus-companies/" + company.getId() + "/trips/" + trip.getId()
                        + "/incidents/" + incId + "/resolve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"actualAction\":\"Đã thoát ùn tắc\",\"resolutionNote\":\"Về bến đúng giờ\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.status").value("RESOLVED"));

        mockMvc.perform(patch("/me/driver-trips/" + trip.getId() + "/status")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"status\":\"COMPLETED\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wsResponse.tripStatus").value("COMPLETED"));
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

    private CompanyMember saveMember(BusCompany co, UserAccount user, CompanyMemberRoleType role) {
        CompanyMember cm = new CompanyMember();
        cm.setCompany(co);
        cm.setUser(user);
        cm.setStatus(CompanyMemberStatus.ACTIVE);
        cm = companyMemberRepository.saveAndFlush(cm);
        companyMemberRoleRepository.saveAndFlush(new CompanyMemberRole(cm, role));
        return cm;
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
