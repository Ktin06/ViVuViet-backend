package com.example.vivuviet.unit;

import com.example.vivuviet.security.JwtService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_SECRET = "vivuviet-unit-test-secret-key-at-least-32-bytes";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void constructor_rejectsSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtService("too-short-secret", 3600, 14, objectMapper))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    @Test
    void generateAndVerifyAccessToken_succeedsForValidToken() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, objectMapper);
        UUID userId = UUID.randomUUID();

        String token = jwtService.generateAccessToken(userId, List.of("ROLE_ADMIN"));
        Optional<JwtService.ParsedToken> parsed = jwtService.parseAndVerify(token);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(userId);
        assertThat(parsed.get().expiresAt()).isNotNull();
    }

    @Test
    void parseAndVerify_rejectsTamperedSignature() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, objectMapper);
        String token = jwtService.generateAccessToken(UUID.randomUUID(), List.of("ROLE_CUSTOMER"));
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThat(jwtService.parseAndVerify(tampered)).isEmpty();
    }

    @Test
    void parseAndVerify_rejectsTokenSignedWithDifferentSecret() {
        JwtService issuer = new JwtService(VALID_SECRET, 3600, 14, objectMapper);
        JwtService verifier = new JwtService("another-completely-different-secret-key-32-bytes", 3600, 14, objectMapper);

        String token = issuer.generateAccessToken(UUID.randomUUID(), List.of("ROLE_DRIVER"));
        assertThat(verifier.parseAndVerify(token)).isEmpty();
    }

    @Test
    void parseAndVerify_rejectsExpiredToken() {
        JwtService jwtService = new JwtService(VALID_SECRET, -10, 14, objectMapper);
        String expiredToken = jwtService.generateAccessToken(UUID.randomUUID(), List.of("ROLE_CUSTOMER"));

        assertThat(jwtService.parseAndVerify(expiredToken)).isEmpty();
    }

    @Test
    void parseAndVerify_rejectsBlankAndMalformedTokens() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, objectMapper);

        assertThat(jwtService.parseAndVerify(null)).isEmpty();
        assertThat(jwtService.parseAndVerify("   ")).isEmpty();
        assertThat(jwtService.parseAndVerify("not.a.valid.jwt.token")).isEmpty();
        assertThat(jwtService.parseAndVerify("only-one-part")).isEmpty();
    }

    @Test
    void generateRefreshToken_generatesUniqueHighEntropyTokens() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600, 14, objectMapper);
        String t1 = jwtService.generateRefreshToken();
        String t2 = jwtService.generateRefreshToken();

        assertThat(t1).isNotBlank().hasSizeGreaterThanOrEqualTo(60);
        assertThat(t2).isNotBlank().isNotEqualTo(t1);
    }
}
