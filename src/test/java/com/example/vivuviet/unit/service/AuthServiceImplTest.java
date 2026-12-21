package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.request.auth.LoginRequest;
import com.example.vivuviet.dto.request.auth.RefreshRequest;
import com.example.vivuviet.dto.request.auth.RegisterRequest;
import com.example.vivuviet.dto.response.auth.MeResponse;
import com.example.vivuviet.dto.response.auth.MyCompanyResponse;
import com.example.vivuviet.dto.response.auth.TokenResponse;
import com.example.vivuviet.entity.auth.AuthSession;
import com.example.vivuviet.entity.auth.BlacklistToken;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.company.CompanyMember;
import com.example.vivuviet.entity.company.CompanyMemberRole;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.auth.AuthSessionRepository;
import com.example.vivuviet.repository.auth.BlacklistTokenRepository;
import com.example.vivuviet.repository.auth.UserRepository;
import com.example.vivuviet.repository.company.CompanyMemberRepository;
import com.example.vivuviet.repository.company.CompanyMemberRoleRepository;
import com.example.vivuviet.security.JwtService;
import com.example.vivuviet.security.LoginAttemptService;
import com.example.vivuviet.service.auth.impl.AuthServiceImpl;
import com.example.vivuviet.util.Enums.*;
import com.example.vivuviet.util.NormalizationUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private UserRepository userRepository;
    @Mock private AuthSessionRepository authSessionRepository;
    @Mock private BlacklistTokenRepository blacklistTokenRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyMemberRoleRepository companyMemberRoleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private LoginAttemptService loginAttemptService;

    @InjectMocks private AuthServiceImpl authService;

    private UserAccount activeUser;

    @BeforeEach
    void setUp() {
        activeUser = new UserAccount();
        activeUser.setId(UUID.randomUUID());
        activeUser.setFullName("Nguyen Van A");
        activeUser.setPhone("0912345678");
        activeUser.setEmail("a@test.vn");
        activeUser.setPasswordHash("encoded-pw");
        activeUser.setAccountStatus(UserAccountStatus.ACTIVE);
    }

    @Test
    void register_validRequest_savesUserAndReturnsMe() {
        RegisterRequest req = new RegisterRequest();
        req.setFullName("  Nguyen Van A ");
        req.setPhone("0912345678");
        req.setEmail("A@TEST.VN");
        req.setPassword("Pass1234!");

        when(userRepository.existsByPhone("0912345678")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("a@test.vn")).thenReturn(false);
        when(passwordEncoder.encode("Pass1234!")).thenReturn("encoded-pw");
        when(userRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        MeResponse res = authService.register(req);

        assertThat(res.getFullName()).isEqualTo("Nguyen Van A");
        assertThat(res.getEmail()).isEqualTo("a@test.vn");
        assertThat(res.getPhone()).isEqualTo("0912345678");
        assertThat(res.getAccountStatus()).isEqualTo(UserAccountStatus.ACTIVE);
        verify(userRepository).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void register_shortPhone_throwsBadRequest() {
        RegisterRequest req = new RegisterRequest();
        req.setFullName("A");
        req.setPhone("12345");
        req.setPassword("Pass1234!");

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("9 chữ số");
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void register_duplicatePhone_throwsConflict() {
        RegisterRequest req = new RegisterRequest();
        req.setFullName("A");
        req.setPhone("0912345678");
        req.setPassword("Pass1234!");
        when(userRepository.existsByPhone("0912345678")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ApplicationException.class)
                .extracting(e -> ((ApplicationException) e).getApplicationCode())
                .isEqualTo(ApplicationCode.USER_EXITS);
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        RegisterRequest req = new RegisterRequest();
        req.setFullName("A");
        req.setPhone("0912345678");
        req.setEmail("a@test.vn");
        req.setPassword("Pass1234!");
        when(userRepository.existsByPhone("0912345678")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("a@test.vn")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Email");
    }

    @Test
    void login_withEmail_issuesAccessAndRefreshTokens() {
        LoginRequest req = new LoginRequest();
        req.setIdentifier("a@test.vn");
        req.setPassword("Pass1234!");

        when(userRepository.findByEmailIgnoreCase("a@test.vn")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("Pass1234!", "encoded-pw")).thenReturn(true);
        when(companyMemberRepository.findActiveMembershipsWithCompany(
                activeUser.getId(), CompanyMemberStatus.ACTIVE, BusCompanyStatus.ACTIVE))
                .thenReturn(List.of());
        when(jwtService.generateAccessToken(any(), any())).thenReturn("jwt-access");
        when(jwtService.generateRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.getAccessTokenSeconds()).thenReturn(900L);
        when(jwtService.getRefreshTokenDays()).thenReturn(14L);

        TokenResponse tokens = authService.login(req, "JUnit");

        assertThat(tokens.getAccessToken()).isEqualTo("jwt-access");
        assertThat(tokens.getRefreshToken()).isEqualTo("raw-refresh-token");
        assertThat(tokens.getTokenType()).isEqualTo("Bearer");
        verify(authSessionRepository).save(any(AuthSession.class));
    }

    @Test
    void login_wrongPassword_throwsUnauthorized() {
        LoginRequest req = new LoginRequest();
        req.setIdentifier("0912345678");
        req.setPassword("wrong");
        when(userRepository.findByPhone("0912345678")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("wrong", "encoded-pw")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(req, "JUnit"))
                .isInstanceOf(ApplicationException.class)
                .extracting(e -> ((ApplicationException) e).getApplicationCode())
                .isEqualTo(ApplicationCode.INVALID_PASSWORD);
    }

    @Test
    void login_suspendedAccount_throwsForbidden() {
        activeUser.setAccountStatus(UserAccountStatus.SUSPENDED);
        LoginRequest req = new LoginRequest();
        req.setIdentifier("a@test.vn");
        req.setPassword("Pass1234!");
        when(userRepository.findByEmailIgnoreCase("a@test.vn")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("Pass1234!", "encoded-pw")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(req, "JUnit"))
                .isInstanceOf(ApplicationException.class)
                .extracting(e -> ((ApplicationException) e).getApplicationCode())
                .isEqualTo(ApplicationCode.USER_DEACTIVATE);
    }

    @Test
    void login_lockedByThrottle_throwsTooManyRequestsBeforeCheckingPassword() {
        LoginRequest req = new LoginRequest();
        req.setIdentifier("0912345678");
        req.setPassword("Pass1234!");
        String key = LoginAttemptService.key("0912345678", "10.0.0.1");
        doThrow(ApplicationException.tooManyRequests("Đăng nhập sai quá nhiều lần"))
                .when(loginAttemptService).checkAllowed(key);

        assertThatThrownBy(() -> authService.login(req, "JUnit", "10.0.0.1"))
                .isInstanceOf(ApplicationException.class)
                .extracting(e -> ((ApplicationException) e).getApplicationCode())
                .isEqualTo(ApplicationCode.TOO_MANY_REQUESTS);
        verify(userRepository, never()).findByPhone(anyString());
        verify(loginAttemptService, never()).recordFailure(anyString());
    }

    @Test
    void login_successful_resetsAttemptCounter() {
        LoginRequest req = new LoginRequest();
        req.setIdentifier("a@test.vn");
        req.setPassword("Pass1234!");
        String key = LoginAttemptService.key("a@test.vn", null);

        when(userRepository.findByEmailIgnoreCase("a@test.vn")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("Pass1234!", "encoded-pw")).thenReturn(true);
        when(companyMemberRepository.findActiveMembershipsWithCompany(
                activeUser.getId(), CompanyMemberStatus.ACTIVE, BusCompanyStatus.ACTIVE))
                .thenReturn(List.of());
        when(jwtService.generateAccessToken(any(), any())).thenReturn("jwt-access");
        when(jwtService.generateRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.getAccessTokenSeconds()).thenReturn(900L);
        when(jwtService.getRefreshTokenDays()).thenReturn(14L);

        authService.login(req, "JUnit");

        verify(loginAttemptService).checkAllowed(key);
        verify(loginAttemptService).reset(key);
        verify(loginAttemptService, never()).recordFailure(anyString());
    }

    @Test
    void login_wrongPassword_recordsFailureForIdentifierAndIp() {
        LoginRequest req = new LoginRequest();
        req.setIdentifier("0912345678");
        req.setPassword("wrong");
        String key = LoginAttemptService.key("0912345678", "10.0.0.2");
        when(userRepository.findByPhone("0912345678")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("wrong", "encoded-pw")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(req, "JUnit", "10.0.0.2"))
                .isInstanceOf(ApplicationException.class);

        verify(loginAttemptService).recordFailure(key);
        verify(loginAttemptService, never()).reset(anyString());
    }

    @Test
    void refresh_validSession_revokesOldAndIssuesNewTokens() {
        RefreshRequest req = new RefreshRequest();
        req.setRefreshToken("raw-refresh");
        AuthSession session = new AuthSession();
        session.setId(UUID.randomUUID());
        session.setUser(activeUser);
        session.setExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2));

        when(authSessionRepository.findByRefreshTokenHashWithUser(NormalizationUtils.sha256Hex("raw-refresh")))
                .thenReturn(Optional.of(session));
        when(companyMemberRepository.findActiveMembershipsWithCompany(
                activeUser.getId(), CompanyMemberStatus.ACTIVE, BusCompanyStatus.ACTIVE))
                .thenReturn(List.of());
        when(jwtService.generateAccessToken(any(), any())).thenReturn("new-access");
        when(jwtService.generateRefreshToken()).thenReturn("new-refresh");
        when(jwtService.getAccessTokenSeconds()).thenReturn(900L);
        when(jwtService.getRefreshTokenDays()).thenReturn(14L);

        TokenResponse res = authService.refresh(req, "JUnit");

        assertThat(res.getAccessToken()).isEqualTo("new-access");
        assertThat(session.getRevokedAt()).isNotNull();
        verify(authSessionRepository, times(2)).save(any(AuthSession.class));
    }

    @Test
    void refresh_revokedSession_throwsUnauthorized() {
        RefreshRequest req = new RefreshRequest();
        req.setRefreshToken("old-refresh");
        AuthSession session = new AuthSession();
        session.setUser(activeUser);
        session.setRevokedAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(5));
        session.setExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1));

        when(authSessionRepository.findByRefreshTokenHashWithUser(anyString())).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> authService.refresh(req, "JUnit"))
                .isInstanceOf(ApplicationException.class)
                .extracting(e -> ((ApplicationException) e).getApplicationCode())
                .isEqualTo(ApplicationCode.INVALID_TOKEN);
    }

    @Test
    void logout_revokesSessionAndBlacklistsAccessToken() {
        AuthSession session = new AuthSession();
        session.setUser(activeUser);
        when(authSessionRepository.findByRefreshTokenHashWithUser(anyString())).thenReturn(Optional.of(session));
        JwtService.ParsedToken parsed = new JwtService.ParsedToken(
                activeUser.getId(), OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(10));
        when(jwtService.parseAndVerify("raw-access")).thenReturn(Optional.of(parsed));
        when(blacklistTokenRepository.existsByTokenHash(anyString())).thenReturn(false);

        authService.logout("raw-refresh", "raw-access");

        assertThat(session.getRevokedAt()).isNotNull();
        verify(blacklistTokenRepository).save(any(BlacklistToken.class));
    }

    @Test
    void getMyCompanies_returnsActiveCompanyWithRoles() {
        BusCompany company = new BusCompany();
        company.setId(UUID.randomUUID());
        company.setName("ViVu Express");
        company.setSlug("vivu");
        company.setStatus(BusCompanyStatus.ACTIVE);

        CompanyMember member = new CompanyMember();
        member.setId(UUID.randomUUID());
        member.setCompany(company);
        member.setUser(activeUser);
        member.setStatus(CompanyMemberStatus.ACTIVE);

        CompanyMemberRole role = new CompanyMemberRole(member, CompanyMemberRoleType.COMPANY_ADMIN);

        when(companyMemberRepository.findActiveMembershipsWithCompany(
                activeUser.getId(), CompanyMemberStatus.ACTIVE, BusCompanyStatus.ACTIVE))
                .thenReturn(List.of(member));
        when(companyMemberRoleRepository.findAllByMembershipIds(List.of(member.getId())))
                .thenReturn(List.of(role));

        List<MyCompanyResponse> companies = authService.getMyCompanies(activeUser);

        assertThat(companies).hasSize(1);
        assertThat(companies.get(0).getCompanyName()).isEqualTo("ViVu Express");
        assertThat(companies.get(0).getRoles()).containsExactly(CompanyMemberRoleType.COMPANY_ADMIN);
    }
}
