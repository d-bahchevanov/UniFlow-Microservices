package com.uniflow.identity.security.jwt.service;

import com.uniflow.identity.enums.Role;
import com.uniflow.identity.model.User;
import com.uniflow.identity.security.jwt.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {
    private static final String ISSUER = "uniflow-identity-service";
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    private static final SecretKey SIGNING_KEY = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecretKey(SECRET);
        jwtProperties.setExpireLength(60_000);
        jwtService = new JwtService(jwtProperties);
    }

    @Test
    void generatesTokenWithStandardClaims() {
        User user = new User("Test", "User", "test@example.com", "test-user", "password", 25, "1234567890", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", 42L);

        String token = jwtService.generateToken(user);
        var parsedToken = Jwts.parser().verifyWith(SIGNING_KEY).requireIssuer(ISSUER).build().parseSignedClaims(token);
        Claims claims = parsedToken.getPayload();

        assertEquals("HS256", parsedToken.getHeader().getAlgorithm());
        assertEquals("test-user", claims.getSubject());
        assertEquals(42L, ((Number) claims.get("userId")).longValue());
        assertEquals("STUDENT", claims.get("role"));
        assertEquals(ISSUER, claims.getIssuer());
        assertNotNull(claims.getExpiration());
    }

    @Test
    void extractsUsernameFromAValidSignedToken() {
        String token = token(ISSUER, Instant.now().plusSeconds(60), null, SIGNING_KEY);

        assertEquals("test-user", jwtService.extractUsername(token));
    }

    @Test
    void acceptsValidToken() {
        assertTrue(jwtService.isTokenValid(token(ISSUER, Instant.now().plusSeconds(60), null, SIGNING_KEY)));
    }

    @Test
    void rejectsExpiredAndWrongIssuerTokens() {
        assertFalse(jwtService.isTokenValid(token(ISSUER, Instant.now().minusSeconds(1), null, SIGNING_KEY)));
        assertFalse(jwtService.isTokenValid(token("unexpected-issuer", Instant.now().plusSeconds(60), null, SIGNING_KEY)));
    }

    @ParameterizedTest
    @EnumSource(SignatureFailureCase.class)
    void rejectsTokensWithInvalidSignatures(SignatureFailureCase failureCase) {
        String invalidToken = switch (failureCase) {
            case DIFFERENT_SIGNING_KEY -> {
                SecretKey differentKey = Keys.hmacShaKeyFor(
                        "abcdef0123456789abcdef0123456789".getBytes(StandardCharsets.UTF_8));
                yield token(ISSUER, Instant.now().plusSeconds(60), null, differentKey);
            }
            case TAMPERED_PAYLOAD -> tamperedPayloadToken();
        };

        assertFalse(jwtService.isTokenValid(invalidToken));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "not.a.jwt"})
    void rejectsBlankAndMalformedTokens(String token) {
        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void tokenGenerationRejectsUserWithoutPersistedIdentity() {
        User user = new User("Test", "User", "test@example.com", "test-user", "password", 25,
                "1234567890", Role.STUDENT);

        assertThrows(IllegalArgumentException.class, () -> jwtService.generateToken(user));
    }

    @Test
    void rejectsMissingRequiredClaims() {
        for (String missingClaim : List.of("sub", "exp", "userId", "role")) {
            assertFalse(jwtService.isTokenValid(token(ISSUER, Instant.now().plusSeconds(60), missingClaim, SIGNING_KEY)), missingClaim);
        }
    }

    @Test
    void rejectsUnknownRole() {
        assertFalse(jwtService.isTokenValid(tokenWithRole("UNKNOWN")));
    }

    @Test
    void rejectsHs512TokenEvenWhenTheConfiguredKeyCanVerifyIt() {
        String longSecret = Base64.getEncoder().encodeToString("0123456789abcdef".repeat(4).getBytes(StandardCharsets.UTF_8));
        SecretKey longKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(longSecret));
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(longSecret);
        JwtService serviceWithLongKey = new JwtService(properties);
        String token = Jwts.builder().issuer(ISSUER).subject("test-user").issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(60))).claim("userId", 1L).claim("role", "STUDENT")
                .signWith(longKey, Jwts.SIG.HS512).compact();

        assertFalse(serviceWithLongKey.isTokenValid(token));
    }

    private String token(String issuer, Instant expiration, String missingClaim, SecretKey signingKey) {
        var builder = Jwts.builder().issuer(issuer).issuedAt(new Date());
        if (!"sub".equals(missingClaim)) {
            builder.subject("test-user");
        }
        if (!"userId".equals(missingClaim)) {
            builder.claim("userId", 1L);
        }
        if (!"role".equals(missingClaim)) {
            builder.claim("role", "STUDENT");
        }
        if (!"exp".equals(missingClaim)) {
            builder.expiration(Date.from(expiration));
        }
        return builder.signWith(signingKey).compact();
    }

    private String tokenWithRole(String role) {
        return Jwts.builder().issuer(ISSUER).subject("test-user").issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(60))).claim("userId", 1L).claim("role", role)
                .signWith(SIGNING_KEY).compact();
    }

    private String tamperedPayloadToken() {
        String[] parts = token(ISSUER, Instant.now().plusSeconds(60), null, SIGNING_KEY).split("\\.");
        char firstPayloadCharacter = parts[1].charAt(0);
        parts[1] = (firstPayloadCharacter == 'a' ? "b" : "a") + parts[1].substring(1);
        return String.join(".", parts);
    }

    private enum SignatureFailureCase {
        DIFFERENT_SIGNING_KEY,
        TAMPERED_PAYLOAD
    }
}