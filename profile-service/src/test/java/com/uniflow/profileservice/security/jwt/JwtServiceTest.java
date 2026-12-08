package com.uniflow.profileservice.security.jwt;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Profile JWT validation and claim extraction")
class JwtServiceTest {
    private static final String ISSUER = "uniflow-identity-service";
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    private static final SecretKey SIGNING_KEY = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecretKey(SECRET);
        jwtProperties.setIssuer(ISSUER);
        jwtService = new JwtService(jwtProperties);
    }

    @Test
    @DisplayName("accepts a signed token with required identity claims")
    void acceptsValidToken() {
        assertTrue(jwtService.isTokenValid(token(ISSUER, Instant.now().plusSeconds(60), null, SIGNING_KEY)));
    }

    @Test
    @DisplayName("extracts issuer, subject, user id, and role from a valid token")
    void extractsClaimsFromValidToken() {
        String token = token(ISSUER, Instant.now().plusSeconds(60), null, SIGNING_KEY);

        var claims = jwtService.parseToken(token);

        assertEquals(ISSUER, claims.getIssuer());
        assertEquals("test-user", claims.getSubject());
        assertEquals(1L, ((Number) claims.get("userId")).longValue());
        assertEquals("STUDENT", claims.get("role", String.class));
        assertEquals("test-user", jwtService.extractUsername(token));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "not.a.jwt"})
    @DisplayName("rejects blank and malformed token strings")
    void rejectsMalformedTokens(String token) {
        assertFalse(jwtService.isTokenValid(token));
        assertThrows(RuntimeException.class, () -> jwtService.parseToken(token));
    }

    @Test
    @DisplayName("rejects expired and wrong-issuer tokens")
    void rejectsExpiredAndWrongIssuerTokens() {
        assertFalse(jwtService.isTokenValid(token(ISSUER, Instant.now().minusSeconds(1), null, SIGNING_KEY)));
        assertFalse(jwtService.isTokenValid(token("unexpected-issuer", Instant.now().plusSeconds(60), null, SIGNING_KEY)));
    }

    @Test
    @DisplayName("rejects tokens signed with a different key")
    void rejectsMalformedSignature() {
        SecretKey differentKey = Keys.hmacShaKeyFor("abcdef0123456789abcdef0123456789".getBytes(StandardCharsets.UTF_8));
        assertFalse(jwtService.isTokenValid(token(ISSUER, Instant.now().plusSeconds(60), null, differentKey)));
    }

    @Test
    @DisplayName("rejects tokens missing required identity claims")
    void rejectsMissingRequiredClaims() {
        for (String missingClaim : List.of("sub", "exp", "userId", "role")) {
            assertFalse(jwtService.isTokenValid(token(ISSUER, Instant.now().plusSeconds(60), missingClaim, SIGNING_KEY)), missingClaim);
        }
    }

    @Test
    @DisplayName("rejects tokens with an unsupported role")
    void rejectsUnknownRole() {
        assertFalse(jwtService.isTokenValid(tokenWithRole("UNKNOWN")));
    }

    @Test
    @DisplayName("rejects a valid signature that uses an algorithm other than HS256")
    void rejectsHs512TokenEvenWhenTheConfiguredKeyCanVerifyIt() {
        String longSecret = Base64.getEncoder().encodeToString("0123456789abcdef".repeat(4).getBytes(StandardCharsets.UTF_8));
        SecretKey longKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(longSecret));
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(longSecret);
        properties.setIssuer(ISSUER);
        String token = Jwts.builder().issuer(ISSUER).subject("test-user").issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(60))).claim("userId", 1L).claim("role", "STUDENT")
                .signWith(longKey, Jwts.SIG.HS512).compact();

        assertFalse(new JwtService(properties).isTokenValid(token));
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
}