package com.example.vivuviet.integration;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.security.LoginAttemptService;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BE-P10 — F-14 (F-MISS-04) login throttle qua HTTP thật (MockMvc):
 * 5 lần sai → các lần 1–5 là 401; lần 6 đúng mật khẩu vẫn 429 kèm Retry-After + mã lỗi;
 * user khác / IP khác không bị ảnh hưởng; đăng ký không bị đếm; đăng nhập đúng không tăng bộ đếm.
 */
class AuthLoginThrottleIntegrationTests extends AbstractAnhApiIntegrationTest {

    @Autowired private LoginAttemptService loginAttemptService;

    private UserAccount userA;
    private UserAccount userB;

    @BeforeEach
    void setUpUsers() {
        loginAttemptService.clearAll();
        userA = saveUser("Khách throttle A");
        userB = saveUser("Khách throttle B");
        userA.setAccountStatus(UserAccountStatus.ACTIVE);
        userB.setAccountStatus(UserAccountStatus.ACTIVE);
    }

    private String loginBody(String identifier, String password) {
        return "{\"wsRequest\":{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}}";
    }

    private MvcResult performLogin(String identifier, String password, String forwardedFor) throws Exception {
        var req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/auth/login")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(loginBody(identifier, password));
        if (forwardedFor != null) {
            req = req.header("X-Forwarded-For", forwardedFor);
        }
        return mockMvc.perform(req).andReturn();
    }

    @Test
    void case01_fiveWrongLogins_thenSixthCorrectPasswordGets429() throws Exception {
        for (int i = 1; i <= 5; i++) {
            MvcResult wrong = performLogin(userA.getEmail(), "WrongPassword!", "10.10.0.1");
            assertThat(wrong.getResponse().getStatus()).as("attempt #" + i).isEqualTo(401);
        }

        MvcResult sixth = performLogin(userA.getEmail(), "Password123!", "10.10.0.1");

        assertThat(sixth.getResponse().getStatus()).isEqualTo(429);
        var body = objectMapper.readTree(sixth.getResponse().getContentAsString());
        assertThat(body.path("code").asInt()).isEqualTo(7);
        assertThat(body.path("message").asString()).contains("Đăng nhập sai quá nhiều lần").contains("phút");
        assertThat(sixth.getResponse().getHeader("Retry-After")).isEqualTo("900");
    }

    @Test
    void case02_fourWrongThenCorrect_returns200AndResetsCounter() throws Exception {
        for (int i = 0; i < 4; i++) {
            assertThat(performLogin(userA.getEmail(), "WrongPassword!", "10.10.0.2").getResponse().getStatus())
                    .isEqualTo(401);
        }
        String key = LoginAttemptService.key(userA.getEmail(), "10.10.0.2");
        assertThat(loginAttemptService.failureCount(key)).isEqualTo(4);

        MvcResult ok = performLogin(userA.getEmail(), "Password123!", "10.10.0.2");

        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        assertThat(loginAttemptService.failureCount(key)).isZero();
        // After reset, 5 more failures are needed to lock again
        for (int i = 0; i < 4; i++) {
            assertThat(performLogin(userA.getEmail(), "WrongPassword!", "10.10.0.2").getResponse().getStatus())
                    .isEqualTo(401);
        }
        assertThat(performLogin(userA.getEmail(), "Password123!", "10.10.0.2").getResponse().getStatus())
                .isEqualTo(200);
    }

    @Test
    void case04_userBIsNotAffectedWhenUserAIsLocked() throws Exception {
        for (int i = 0; i < 5; i++) {
            performLogin(userA.getEmail(), "WrongPassword!", "10.10.0.3");
        }
        assertThat(performLogin(userA.getEmail(), "Password123!", "10.10.0.3").getResponse().getStatus())
                .isEqualTo(429);

        MvcResult bRes = performLogin(userB.getEmail(), "Password123!", "10.10.0.3");

        assertThat(bRes.getResponse().getStatus()).isEqualTo(200);
        assertThat(objectMapper.readTree(bRes.getResponse().getContentAsString())
                .path("wsResponse").path("accessToken").asString()).isNotBlank();
    }

    @Test
    void case05_otherIpIsNotAffectedWhenSameUserLocked() throws Exception {
        for (int i = 0; i < 5; i++) {
            performLogin(userA.getEmail(), "WrongPassword!", "10.10.0.4");
        }
        assertThat(performLogin(userA.getEmail(), "Password123!", "10.10.0.4").getResponse().getStatus())
                .isEqualTo(429);

        MvcResult otherIp = performLogin(userA.getEmail(), "Password123!", "10.10.0.5");

        assertThat(otherIp.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void case06_response429_hasRetryAfterAndTooManyRequestsCode() throws Exception {
        String identifier = userA.getPhone();
        for (int i = 0; i < 5; i++) {
            performLogin(identifier, "WrongPassword!", "10.10.0.6");
        }

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/auth/login")
                        .header("X-Forwarded-For", "10.10.0.6")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(loginBody(identifier, "Password123!")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"))
                .andExpect(jsonPath("$.code").value(7))
                .andExpect(jsonPath("$.wsResponse").doesNotExist());
    }

    @Test
    void case08_registerAndRefreshAreNotCounted() throws Exception {
        String phone = "08" + phoneDigits();
        String email = "throttle-reg-" + unique + "@a.test";
        String registerBody = """
                {"wsRequest":{"fullName":"Khách đăng ký throttle","email":"%s","phone":"%s","password":"Password123!"}}
                """.formatted(email, phone);
        for (int i = 0; i < 6; i++) {
            MvcResult res = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .post("/auth/register")
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content(registerBody))
                    .andReturn();
            // first creates (200), the rest conflict (409)/validation (400) — never 429 and never counts as login attempt
            assertThat(res.getResponse().getStatus()).isIn(200, 409, 400);
        }
        assertThat(loginAttemptService.isLocked(LoginAttemptService.key(email, "unknown"))).isFalse();

        // Refresh endpoint also not throttled: valid login then refresh keeps working after failed login attempts
        MvcResult login = performLogin(userB.getEmail(), "Password123!", "10.10.0.8");
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String refresh = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("wsResponse").path("refreshToken").asString();
        for (int i = 0; i < 5; i++) {
            performLogin(userB.getEmail(), "WrongPassword!", "10.10.0.9");
        }
        assertThat(performLogin(userB.getEmail(), "Password123!", "10.10.0.9").getResponse().getStatus())
                .isEqualTo(429);
        MvcResult refreshed = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/auth/refresh")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"wsRequest\":{\"refreshToken\":\"" + refresh + "\"}}"))
                .andReturn();
        assertThat(refreshed.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void successfulLogin_doesNotIncrementFailureCounter() throws Exception {
        String key = LoginAttemptService.key(userA.getEmail(), "10.10.0.10");
        for (int i = 0; i < 3; i++) {
            assertThat(performLogin(userA.getEmail(), "Password123!", "10.10.0.10").getResponse().getStatus())
                    .isEqualTo(200);
        }
        assertThat(loginAttemptService.failureCount(key)).isZero();
        assertThat(loginAttemptService.isLocked(key)).isFalse();
    }

    @Test
    void loginWithoutForwardedHeader_usesRemoteAddressKey() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(performLogin(userA.getEmail(), "WrongPassword!", null).getResponse().getStatus())
                    .isEqualTo(401);
        }
        assertThat(performLogin(userA.getEmail(), "Password123!", null).getResponse().getStatus()).isEqualTo(429);
        // Key must be identifier|remoteAddr (127.0.0.1 in MockMvc), not identifier|unknown
        assertThat(loginAttemptService.isLocked(LoginAttemptService.key(userA.getEmail(), "127.0.0.1"))).isTrue();
    }

    @Test
    void forwardedHeaderWithMultipleIps_firstIpIsUsedAsClientKey() throws Exception {
        String key = LoginAttemptService.key(userA.getEmail(), "203.0.113.9");
        for (int i = 0; i < 5; i++) {
            performLogin(userA.getEmail(), "WrongPassword!", "203.0.113.9, 10.0.0.1");
        }
        assertThat(loginAttemptService.isLocked(key)).isTrue();
        assertThat(performLogin(userA.getEmail(), "Password123!", "203.0.113.9, 10.0.0.1").getResponse().getStatus())
                .isEqualTo(429);
    }
}
