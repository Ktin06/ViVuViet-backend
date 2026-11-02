package com.example.vivuviet;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.entity.company.DriverProfile;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.repository.company.DriverProfileRepository;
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

import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthRbacNegativeIntegrationTests {

    @Autowired private WebApplicationContext wac;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private BusCompanyRepository busCompanyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Autowired private DriverProfileRepository driverProfileRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void rbacAndTokenGuards_enforce401And403AcrossRolesAndTenants() throws Exception {
        String u = UUID.randomUUID().toString().substring(0, 8);
        String digits = (u.replaceAll("[^0-9]", "3") + "3333333").substring(0, 7);

        BusCompany coA = saveCompany("Rbac Co A " + u, "rbac-a-" + u);
        BusCompany coB = saveCompany("Rbac Co B " + u, "rbac-b-" + u);

        UserAccount customer = saveUser("rbac-cust-" + u + "@test.vn", "091" + digits, "Customer");
        UserAccount adminA = saveUser("rbac-adma-" + u + "@test.vn", "092" + digits, "Admin A");
        UserAccount driverA = saveUser("rbac-drva-" + u + "@test.vn", "098" + digits, "Driver A");

        CompanyMember mAdminA = saveMember(coA, adminA, CompanyMemberRoleType.COMPANY_ADMIN);
        CompanyMember mDrvA = saveMember(coA, driverA, CompanyMemberRoleType.DRIVER);

        DriverProfile dp = new DriverProfile();
        dp.setMembership(mDrvA);
        dp.setEmployeeCode("DRV-RBAC-" + u);
        dp.setLicenseNumber("GPLX-R-" + u);
        dp.setLicenseClass(LicenseClass.D2.name());
        dp.setLicenseExpiresOn(LocalDate.now().plusYears(2));
        dp.setStatus(DriverProfileStatus.ACTIVE);
        driverProfileRepository.saveAndFlush(dp);

        // 1. Unauthenticated access -> 401
        mockMvc.perform(get("/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/me/driver-trips")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/bus-companies/" + coA.getId() + "/trips")).andExpect(status().isUnauthorized());

        // 2. Wrong password & invalid refresh token -> 401
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"identifier\":\"" + customer.getEmail() + "\",\"password\":\"WrongPass!\"}}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"refreshToken\":\"invalid-refresh-token\"}}"))
                .andExpect(status().isUnauthorized());

        String customerToken = login(customer.getEmail(), "Password123!");
        String adminAToken = login(adminA.getEmail(), "Password123!");
        String driverAToken = login(driverA.getEmail(), "Password123!");

        // 3. Customer -> 403 on company admin & driver endpoints
        mockMvc.perform(get("/bus-companies/" + coA.getId() + "/trips")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/me/driver-trips")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // 4. Driver -> 403 on company admin endpoints
        mockMvc.perform(get("/bus-companies/" + coA.getId() + "/trips")
                        .header("Authorization", "Bearer " + driverAToken))
                .andExpect(status().isForbidden());

        // 5. Tenant isolation: Admin A -> 403 on Company B endpoints
        mockMvc.perform(get("/bus-companies/" + coB.getId() + "/trips")
                        .header("Authorization", "Bearer " + adminAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/bus-companies/" + coA.getId() + "/trips")
                        .header("Authorization", "Bearer " + adminAToken))
                .andExpect(status().isOk());
    }

    private BusCompany saveCompany(String name, String slug) {
        BusCompany c = new BusCompany();
        c.setName(name);
        c.setSlug(slug);
        c.setTimezone("Asia/Ho_Chi_Minh");
        c.setStatus(BusCompanyStatus.ACTIVE);
        return busCompanyRepository.saveAndFlush(c);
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
