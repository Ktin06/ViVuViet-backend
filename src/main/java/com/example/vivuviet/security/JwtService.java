package com.example.vivuviet.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String HMAC_ALG = "HmacSHA256";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Set<String> INSECURE_PLACEHOLDER_SECRETS = Set.of(
            "change-this-to-a-strong-secret-at-least-32-characters",
            "dev-only-secret-key-change-me-at-least-32-bytes"
    );

    private final byte[] secretBytes;
    private final long accessTokenSeconds;
    private final long refreshTokenDays;
    private final ObjectMapper objectMapper;

    public JwtService(
            @Value("${app.auth.jwt-secret:}") String jwtSecret,
            @Value("${app.auth.access-token-seconds:3600}") long accessTokenSeconds,
            @Value("${app.auth.refresh-token-days:14}") long refreshTokenDays,
            Environment environment,
            ObjectMapper objectMapper
    ) {
        if (jwtSecret == null || jwtSecret.isBlank() || INSECURE_PLACEHOLDER_SECRETS.contains(jwtSecret.trim())) {
            if (!isDevOrTest(environment)) {
                throw new IllegalStateException(
                        "AUTH_JWT_SECRET must be set (>=32 bytes) outside dev/test; refusing a blank or public placeholder secret");
            }
            byte[] generated = new byte[32];
            SECURE_RANDOM.nextBytes(generated);
            this.secretBytes = generated;
            log.warn("AUTH_JWT_SECRET is unset or uses a public placeholder; generated an ephemeral 256-bit signing key in memory");
        } else {
            byte[] candidate = jwtSecret.getBytes(StandardCharsets.UTF_8);
            if (candidate.length < 32) {
                throw new IllegalArgumentException("app.auth.jwt-secret must be at least 32 bytes");
            }
            this.secretBytes = candidate;
        }
        this.accessTokenSeconds = accessTokenSeconds;
        this.refreshTokenDays = refreshTokenDays;
        this.objectMapper = objectMapper;
    }

    private static boolean isDevOrTest(Environment environment) {
        return environment != null && environment.acceptsProfiles(Profiles.of("dev", "test"));
    }

    public long getAccessTokenSeconds() {
        return accessTokenSeconds;
    }

    public long getRefreshTokenDays() {
        return refreshTokenDays;
    }

    public String generateAccessToken(UUID userId, List<String> authorities) {
        long now = Instant.now().getEpochSecond();
        long exp = now + accessTokenSeconds;

        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", userId.toString());
        payload.put("auth", authorities);
        payload.put("iat", now);
        payload.put("exp", exp);
        payload.put("jti", UUID.randomUUID().toString());

        String headerPart = encodeJson(header);
        String payloadPart = encodeJson(payload);
        String signingInput = headerPart + "." + payloadPart;
        String signaturePart = sign(signingInput);
        return signingInput + "." + signaturePart;
    }

    public String generateRefreshToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return URL_ENCODER.encodeToString(bytes);
    }

    public Optional<ParsedToken> parseAndVerify(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        String[] parts = token.split("\\.");
        if (parts.length != 3) return Optional.empty();

        String expectedSig = sign(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }

        try {
            byte[] payloadBytes = URL_DECODER.decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
            Object subObj = claims.get("sub");
            Object expObj = claims.get("exp");
            if (subObj == null || expObj == null) return Optional.empty();

            long expEpoch = ((Number) expObj).longValue();
            if (Instant.now().getEpochSecond() >= expEpoch) return Optional.empty();

            UUID userId = UUID.fromString(subObj.toString());
            OffsetDateTime expiresAt = OffsetDateTime.ofInstant(Instant.ofEpochSecond(expEpoch), ZoneOffset.UTC);
            return Optional.of(new ParsedToken(userId, expiresAt));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String encodeJson(Map<String, Object> map) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(map);
            return URL_ENCODER.encodeToString(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize JWT part", ex);
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
            return URL_ENCODER.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign JWT", ex);
        }
    }

    public record ParsedToken(UUID userId, OffsetDateTime expiresAt) {
    }
}
