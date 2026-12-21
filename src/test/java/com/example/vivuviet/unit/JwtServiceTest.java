package com.example.vivuviet.unit;

import com.example.vivuviet.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_SECRET = "vivuviet-unit-test-secret-key-at-least-32-bytes";
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static MockEnvironment devEnvironment() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");
        return env;
    }

    @Test
    void constructor_rejectsSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtService("too-short-secret", 3600, 14, devEnvironment(), objectMapper))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    @Test
    void generateAndVerifyAccessToken_succeedsForValidToken() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, devEnvironment(), objectMapper);
        UUID userId = UUID.randomUUID();

        String token = jwtService.generateAccessToken(userId, List.of("ROLE_ADMIN"));
        Optional<JwtService.ParsedToken> parsed = jwtService.parseAndVerify(token);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(userId);
        assertThat(parsed.get().expiresAt()).isNotNull();
    }

    @Test
    void parseAndVerify_rejectsTamperedSignature() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, devEnvironment(), objectMapper);
        String token = jwtService.generateAccessToken(UUID.randomUUID(), List.of("ROLE_CUSTOMER"));
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThat(jwtService.parseAndVerify(tampered)).isEmpty();
    }

    @Test
    void parseAndVerify_rejectsTokenSignedWithDifferentSecret() {
        JwtService issuer = new JwtService(VALID_SECRET, 3600, 14, devEnvironment(), objectMapper);
        JwtService verifier = new JwtService("another-completely-different-secret-key-32-bytes", 3600, 14, devEnvironment(), objectMapper);

        String token = issuer.generateAccessToken(UUID.randomUUID(), List.of("ROLE_DRIVER"));
        assertThat(verifier.parseAndVerify(token)).isEmpty();
    }

    @Test
    void parseAndVerify_rejectsExpiredToken() {
        JwtService jwtService = new JwtService(VALID_SECRET, -10, 14, devEnvironment(), objectMapper);
        String expiredToken = jwtService.generateAccessToken(UUID.randomUUID(), List.of("ROLE_CUSTOMER"));

        assertThat(jwtService.parseAndVerify(expiredToken)).isEmpty();
    }

    @Test
    void parseAndVerify_rejectsBlankAndMalformedTokens() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, devEnvironment(), objectMapper);

        assertThat(jwtService.parseAndVerify(null)).isEmpty();
        assertThat(jwtService.parseAndVerify("   ")).isEmpty();
        assertThat(jwtService.parseAndVerify("not.a.valid.jwt.token")).isEmpty();
        assertThat(jwtService.parseAndVerify("only-one-part")).isEmpty();
    }

    @Test
    void generateRefreshToken_generatesUniqueHighEntropyTokens() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, devEnvironment(), objectMapper);
        String t1 = jwtService.generateRefreshToken();
        String t2 = jwtService.generateRefreshToken();

        assertThat(t1).isNotBlank().hasSizeGreaterThanOrEqualTo(60);
        assertThat(t2).isNotBlank().isNotEqualTo(t1);
    }

    @Test
    void constructor_blankOrPublicPlaceholderSecret_usesEphemeralKeyRejectingForgedTokens() throws Exception {
        String placeholder = "change-this-to-a-strong-secret-at-least-32-characters";
        JwtService serverWithBlank = new JwtService("", 3600, 14, devEnvironment(), objectMapper);
        JwtService serverWithPlaceholder = new JwtService(placeholder, 3600, 14, devEnvironment(), objectMapper);

        UUID userId = UUID.randomUUID();
        String legitimateToken = serverWithBlank.generateAccessToken(userId, List.of("COMPANY_ADMIN"));
        assertThat(serverWithBlank.parseAndVerify(legitimateToken)).isPresent();

        // Offline attacker signing HS256 directly with the public placeholder string must be rejected
        String forgedToken = forgeHs256Jwt(userId, placeholder);
        assertThat(serverWithBlank.parseAndVerify(forgedToken)).isEmpty();
        assertThat(serverWithPlaceholder.parseAndVerify(forgedToken)).isEmpty();
    }

    @Test
    void constructor_blankSecretOutsideDevTest_failsFastWithIllegalState() {
        assertThatThrownBy(() -> new JwtService("", 3600, 14, new MockEnvironment(), objectMapper))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AUTH_JWT_SECRET must be set");
    }

    @Test
    void constructor_publicPlaceholderSecretOutsideDevTest_failsFast() {
        String placeholder = "change-this-to-a-strong-secret-at-least-32-characters";
        assertThatThrownBy(() -> new JwtService(placeholder, 3600, 14, new MockEnvironment(), objectMapper))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AUTH_JWT_SECRET must be set");
    }

    @Test
    void constructor_shortSecret31Bytes_rejectedAlsoOutsideDevTest() {
        assertThatThrownBy(() -> new JwtService("a".repeat(31), 3600, 14, new MockEnvironment(), objectMapper))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    @Test
    void constructor_strongSecretInProdLikeEnvironment_signsAndVerifies() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, new MockEnvironment(), objectMapper);
        UUID userId = UUID.randomUUID();

        String token = jwtService.generateAccessToken(userId, List.of("ROLE_CUSTOMER"));

        assertThat(jwtService.parseAndVerify(token)).isPresent();
    }

    @Test
    void ephemeralKey_differsBetweenInstances_tokensFromPreviousInstanceRejected() {
        JwtService previousInstance = new JwtService("", 3600, 14, devEnvironment(), objectMapper);
        JwtService restartedInstance = new JwtService("", 3600, 14, devEnvironment(), objectMapper);
        String tokenFromPreviousRun = previousInstance.generateAccessToken(UUID.randomUUID(), List.of("ROLE_CUSTOMER"));

        assertThat(restartedInstance.parseAndVerify(tokenFromPreviousRun)).isEmpty();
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
}
