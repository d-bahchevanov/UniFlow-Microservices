package com.example.gatewayserver.security.jwt;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
        jwtProperties.setIssuer(ISSUER);
        jwtService = new JwtService(jwtProperties);
    }

    @Test
    void acceptsValidToken() {
        assertTrue(jwtService.isValid(token(ISSUER, Instant.now().plusSeconds(60), null, SIGNING_KEY)));
    }

    @Test
    void rejectsExpiredAndWrongIssuerTokens() {
        assertFalse(jwtService.isValid(token(ISSUER, Instant.now().minusSeconds(1), null, SIGNING_KEY)));
        assertFalse(jwtService.isValid(token("unexpected-issuer", Instant.now().plusSeconds(60), null, SIGNING_KEY)));
    }

    @Test
    void rejectsMalformedSignature() {
        SecretKey differentKey = Keys.hmacShaKeyFor("abcdef0123456789abcdef0123456789".getBytes(StandardCharsets.UTF_8));
        assertFalse(jwtService.isValid(token(ISSUER, Instant.now().plusSeconds(60), null, differentKey)));
    }

    @Test
    void rejectsMissingRequiredClaims() {
        for (String missingClaim : List.of("sub", "exp", "userId", "role")) {
            assertFalse(jwtService.isValid(token(ISSUER, Instant.now().plusSeconds(60), missingClaim, SIGNING_KEY)), missingClaim);
        }
    }

    @Test
    void rejectsUnknownRole() {
        assertFalse(jwtService.isValid(tokenWithRole("UNKNOWN")));
    }

    @Test
    void rejectsHs512TokenEvenWhenTheConfiguredKeyCanVerifyIt() {
        String longSecret = Base64.getEncoder().encodeToString("0123456789abcdef".repeat(4).getBytes(StandardCharsets.UTF_8));
        SecretKey longKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(longSecret));
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(longSecret);
        properties.setIssuer(ISSUER);
        String token = Jwts.builder().issuer(ISSUER).subject("test-user").issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(60))).claim("userId", 1L).claim("role", "STUDENT")
                .signWith(longKey, Jwts.SIG.HS512).compact();

        assertFalse(new JwtService(properties).isValid(token));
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