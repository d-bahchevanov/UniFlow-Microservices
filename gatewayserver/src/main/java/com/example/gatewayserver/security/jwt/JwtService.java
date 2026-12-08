package com.example.gatewayserver.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Set;

@Service
public class JwtService {
    private static final Set<String> VALID_ROLES = Set.of("STUDENT", "PROFESSOR", "ADMIN", "NON_ALIGNED");
    private final JwtProperties jwtProperties;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    private SecretKey getKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtProperties.getSecretKey());
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public Claims extractClaims(String token) {
        Jws<Claims> parsedToken = Jwts.parser()
                .verifyWith(getKey())
                .requireIssuer(jwtProperties.getIssuer())
                .build()
                .parseSignedClaims(token);
        if (!"HS256".equals(parsedToken.getHeader().getAlgorithm())) {
            throw new IllegalArgumentException("JWT must use HS256");
        }
        Claims claims = parsedToken.getPayload();
        String subject = claims.getSubject();
        Object userId = claims.get("userId");
        String role = claims.get("role", String.class);
        Date expiration = claims.getExpiration();
        if (subject == null || subject.isBlank() || !(userId instanceof Number number) || number.longValue() <= 0
                || role == null || !VALID_ROLES.contains(role) || expiration == null || !expiration.after(new Date())) {
            throw new IllegalArgumentException("JWT is missing required identity claims");
        }
        return claims;
    }

    public boolean isValid(String token) {
        try {
            extractClaims(token);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }
}