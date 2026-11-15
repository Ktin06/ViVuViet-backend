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

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
