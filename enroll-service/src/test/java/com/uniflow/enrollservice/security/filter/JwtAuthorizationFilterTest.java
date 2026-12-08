package com.uniflow.enrollservice.security.filter;

import com.uniflow.enrollservice.security.jwt.JwtProperties;
import com.uniflow.enrollservice.security.jwt.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtAuthorizationFilterTest {
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsMalformedBearerTokenAndContinuesChain() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer malformed");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous-user", "", List.of()));
        AtomicBoolean chainInvoked = new AtomicBoolean();
        FilterChain chain = (servletRequest, servletResponse) -> chainInvoked.set(true);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void rejectsExpiredBearerTokenAndClearsSecurityContext() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + expiredToken());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous-user", "", List.of()));
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(request, new MockHttpServletResponse(),
                (servletRequest, servletResponse) -> chainInvoked.set(true));

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void authenticatesSubjectAndRoleFromValidBearerToken() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties));
        String token = Jwts.builder()
                .issuer("uniflow-identity-service")
                .subject("professor-user")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .claim("userId", 42L)
                .claim("role", "PROFESSOR")
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)))
                .compact();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        AtomicBoolean chainInvoked = new AtomicBoolean();
        FilterChain chain = (servletRequest, servletResponse) -> chainInvoked.set(true);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertEquals("professor-user", authentication.getPrincipal());
        assertEquals("ROLE_PROFESSOR", authentication.getAuthorities().iterator().next().getAuthority());
        assertTrue(chainInvoked.get());
    }

    @Test
    void continuesUnauthenticatedWhenAuthorizationHeaderIsMissing() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties));
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(),
                (servletRequest, servletResponse) -> chainInvoked.set(true));

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private static String expiredToken() {
        var signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        return Jwts.builder().issuer("uniflow-identity-service").subject("professor-user")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000)).claim("userId", 42L)
                .claim("role", "PROFESSOR").signWith(signingKey).compact();
    }
}