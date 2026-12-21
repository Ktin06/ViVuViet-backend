package com.example.vivuviet.service.auth.impl;

import com.example.vivuviet.dto.request.auth.LoginRequest;
import com.example.vivuviet.dto.request.auth.RefreshRequest;
import com.example.vivuviet.dto.request.auth.RegisterRequest;
import com.example.vivuviet.dto.response.auth.MeResponse;
import com.example.vivuviet.dto.response.auth.MyCompanyResponse;
import com.example.vivuviet.dto.response.auth.TokenResponse;
import com.example.vivuviet.entity.auth.AuthSession;
import com.example.vivuviet.entity.auth.BlacklistToken;
import com.example.vivuviet.entity.auth.UserAccount;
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
import com.example.vivuviet.service.auth.AuthService;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import com.example.vivuviet.util.Enums.CompanyMemberRoleType;
import com.example.vivuviet.util.Enums.CompanyMemberStatus;
import com.example.vivuviet.util.Enums.UserAccountStatus;
import com.example.vivuviet.util.NormalizationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final AuthSessionRepository authSessionRepository;
    private final BlacklistTokenRepository blacklistTokenRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyMemberRoleRepository companyMemberRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttemptService;

    @Override
    @Transactional
    public MeResponse register(RegisterRequest request) {
        String phone = NormalizationUtils.normalizePhone(request.getPhone());
        String email = NormalizationUtils.normalizeEmail(request.getEmail());
        if (phone == null || phone.length() < 9) {
            throw ApplicationException.badRequest("Số điện thoại phải có ít nhất 9 chữ số");
        }
        if (userRepository.existsByPhone(phone)) {
            throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Số điện thoại đã được đăng ký");
        }
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            throw ApplicationException.conflict(ApplicationCode.USER_EXITS, "Email đã được đăng ký");
        }

        UserAccount user = new UserAccount();
        user.setFullName(request.getFullName().trim());
        user.setPhone(phone);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        return buildMeResponse(user, List.of(), List.of());
    }

    @Override
    @Transactional
    public TokenResponse login(LoginRequest request, String deviceInfo) {
        return login(request, deviceInfo, null);
    }

    @Override
    @Transactional
    public TokenResponse login(LoginRequest request, String deviceInfo, String clientIp) {
        String identifier = request.getIdentifier().trim();
        String attemptKey = LoginAttemptService.key(identifier, clientIp);
        loginAttemptService.checkAllowed(attemptKey);
        UserAccount user = identifier.contains("@")
                ? userRepository.findByEmailIgnoreCase(NormalizationUtils.normalizeEmail(identifier)).orElse(null)
                : userRepository.findByPhone(NormalizationUtils.normalizePhone(identifier)).orElse(null);

        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(attemptKey);
            throw ApplicationException.unauthorized(
                    ApplicationCode.INVALID_PASSWORD, "Thông tin đăng nhập hoặc mật khẩu không đúng");
        }
        if (user.getAccountStatus() != UserAccountStatus.ACTIVE) {
            throw new ApplicationException(
                    ApplicationCode.USER_DEACTIVATE, HttpStatus.FORBIDDEN, "Tài khoản đang bị khóa hoặc chưa kích hoạt");
        }
        loginAttemptService.reset(attemptKey);

        return issueTokens(user, deviceInfo);
    }

    @Override
    @Transactional
    public TokenResponse refresh(RefreshRequest request, String deviceInfo) {
        String tokenHash = NormalizationUtils.sha256Hex(request.getRefreshToken().trim());
        AuthSession session = authSessionRepository.findByRefreshTokenHashWithUser(tokenHash)
                .orElseThrow(() -> ApplicationException.unauthorized(
                        ApplicationCode.INVALID_TOKEN, "Refresh token không hợp lệ"));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)) {
            throw ApplicationException.unauthorized(
                    ApplicationCode.INVALID_TOKEN, "Phiên đăng nhập đã hết hạn hoặc bị thu hồi");
        }
        UserAccount user = session.getUser();
        if (user.getAccountStatus() != UserAccountStatus.ACTIVE) {
            throw new ApplicationException(
                    ApplicationCode.USER_DEACTIVATE, HttpStatus.FORBIDDEN, "Tài khoản đang bị khóa");
        }

        session.setRevokedAt(now);
        authSessionRepository.save(session);
        return issueTokens(user, deviceInfo);
    }

    @Override
    @Transactional
    public void logout(String refreshToken, String rawAccessToken) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (refreshToken != null && !refreshToken.isBlank()) {
            String refreshHash = NormalizationUtils.sha256Hex(refreshToken.trim());
            authSessionRepository.findByRefreshTokenHashWithUser(refreshHash).ifPresent(session -> {
                if (session.getRevokedAt() == null) {
                    session.setRevokedAt(now);
                    authSessionRepository.save(session);
                }
            });
        }
        if (rawAccessToken != null && !rawAccessToken.isBlank()) {
            jwtService.parseAndVerify(rawAccessToken).ifPresent(parsed -> {
                String accessHash = NormalizationUtils.sha256Hex(rawAccessToken);
                if (!blacklistTokenRepository.existsByTokenHash(accessHash)) {
                    BlacklistToken blacklist = new BlacklistToken();
                    blacklist.setTokenHash(accessHash);
                    blacklist.setExpiresAt(parsed.expiresAt());
                    blacklistTokenRepository.save(blacklist);
                }
            });
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MeResponse getMe(UserAccount user) {
        List<MyCompanyResponse> companies = getMyCompanies(user);
        List<String> authorities = extractAuthorities(companies);
        return buildMeResponse(user, authorities, companies);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MyCompanyResponse> getMyCompanies(UserAccount user) {
        List<CompanyMember> memberships = companyMemberRepository.findActiveMembershipsWithCompany(
                user.getId(), CompanyMemberStatus.ACTIVE, BusCompanyStatus.ACTIVE);
        if (memberships.isEmpty()) return List.of();

        List<UUID> membershipIds = memberships.stream().map(CompanyMember::getId).toList();
        Map<UUID, List<CompanyMemberRoleType>> rolesByMembership = companyMemberRoleRepository
                .findAllByMembershipIds(membershipIds).stream()
                .collect(Collectors.groupingBy(
                        r -> r.getId().getMembershipId(),
                        Collectors.mapping(CompanyMemberRole::getRole, Collectors.toList())));

        return memberships.stream()
                .map(cm -> MyCompanyResponse.builder()
                        .companyId(cm.getCompany().getId())
                        .companyName(cm.getCompany().getName())
                        .companySlug(cm.getCompany().getSlug())
                        .hotline(cm.getCompany().getHotline())
                        .timezone(cm.getCompany().getTimezone())
                        .companyStatus(cm.getCompany().getStatus())
                        .membershipStatus(cm.getStatus())
                        .joinedAt(cm.getJoinedAt())
                        .roles(rolesByMembership.getOrDefault(cm.getId(), List.of()))
                        .build())
                .toList();
    }

    private TokenResponse issueTokens(UserAccount user, String deviceInfo) {
        List<MyCompanyResponse> companies = getMyCompanies(user);
        List<String> authorities = extractAuthorities(companies);

        String accessToken = jwtService.generateAccessToken(user.getId(), authorities);
        String refreshToken = jwtService.generateRefreshToken();

        AuthSession session = new AuthSession();
        session.setUser(user);
        session.setRefreshTokenHash(NormalizationUtils.sha256Hex(refreshToken));
        session.setDeviceInfo(NormalizationUtils.trimToNull(deviceInfo));
        session.setExpiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusDays(jwtService.getRefreshTokenDays()));
        authSessionRepository.save(session);

        MeResponse me = buildMeResponse(user, authorities, companies);
        return TokenResponse.builder()
                .tokenType("Bearer")
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(jwtService.getAccessTokenSeconds())
                .user(me)
                .companies(companies)
                .build();
    }

    private List<String> extractAuthorities(List<MyCompanyResponse> companies) {
        return companies.stream()
                .flatMap(c -> c.getRoles().stream().map(role -> role.name() + ":" + c.getCompanyId()))
                .toList();
    }

    private MeResponse buildMeResponse(UserAccount user, List<String> authorities, List<MyCompanyResponse> companies) {
        return MeResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .accountStatus(user.getAccountStatus())
                .createdAt(user.getCreatedAt())
                .authorities(authorities)
                .companies(companies)
                .build();
    }
}
