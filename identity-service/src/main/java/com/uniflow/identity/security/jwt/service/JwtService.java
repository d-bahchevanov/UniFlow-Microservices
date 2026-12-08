package com.uniflow.identity.security.jwt.service;
import com.uniflow.identity.model.User;
import com.uniflow.identity.security.jwt.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Service
@AllArgsConstructor
public class JwtService {
    private static final Set<String> VALID_ROLES = Set.of("STUDENT", "PROFESSOR", "ADMIN", "NON_ALIGNED");
    private final JwtProperties jwtProperties;

    public String generateToken(User user) {
        if (user.getId() == null || user.getId() <= 0 || user.getUsername() == null || user.getUsername().isBlank()
                || user.getRole() == null || jwtProperties.getExpireLength() <= 0
                || jwtProperties.getIssuer() == null || jwtProperties.getIssuer().isBlank()) {
            throw new IllegalArgumentException("Cannot issue a token with incomplete identity or JWT configuration");
        }
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("role", user.getRole().name());
        long issuedAt = System.currentTimeMillis();
        return Jwts.builder().claims().add(claims)
                .subject(user.getUsername()).issuedAt(new Date(issuedAt))
                .expiration(new Date(issuedAt + jwtProperties.getExpireLength()))
                .and().issuer(jwtProperties.getIssuer()).signWith(getKey(), Jwts.SIG.HS256)
                .compact();
    }

    private SecretKey getKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtProperties.getSecretKey());
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String extractUsername(String token) {
        return parseToken(token).getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            parseToken(token);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public Claims parseToken(String token) {
        Jws<Claims> parsedToken = Jwts.parser().verifyWith(getKey())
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
}
