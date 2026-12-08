package com.uniflow.profileservice.security.filter;

import com.uniflow.profileservice.security.jwt.JwtProperties;
import com.uniflow.profileservice.security.jwt.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("JWT authorization filter unit tests")
class JwtAuthorizationFilterTest {
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("clears existing authentication after a malformed bearer token and continues the chain")
    void rejectsMalformedBearerTokenAndContinuesChain() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties), mock(UserDetailsService.class));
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
    @DisplayName("clears existing authentication after an expired bearer token and continues the chain")
    void rejectsExpiredBearerTokenAndClearsSecurityContext() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties), mock(UserDetailsService.class));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + expiredToken());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous-user", "", java.util.List.of()));
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(request, new MockHttpServletResponse(),
                (servletRequest, servletResponse) -> chainInvoked.set(true));

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("loads user details and authenticates a valid bearer token")
    void authenticatesValidBearerToken() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        UserDetailsService userDetailsService = mock(UserDetailsService.class);
        when(userDetailsService.loadUserByUsername("ada"))
                .thenReturn(User.withUsername("ada").password("").authorities("ROLE_STUDENT").build());
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties), userDetailsService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + validToken());
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(request, new MockHttpServletResponse(), (servletRequest, servletResponse) -> chainInvoked.set(true));

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertTrue(chainInvoked.get());
        assertNotNull(authentication);
        assertEquals("ada", authentication.getName());
        assertEquals(List.of(new SimpleGrantedAuthority("ROLE_STUDENT")), authentication.getAuthorities());
        assertNotNull(authentication.getDetails());
        verify(userDetailsService).loadUserByUsername("ada");
    }

    @Test
    @DisplayName("continues without authenticating when the request has no bearer header")
    void leavesContextUnauthenticatedWithoutBearerHeader() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthorizationFilter filter = new JwtAuthorizationFilter(new JwtService(properties), mock(UserDetailsService.class));
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(),
                (servletRequest, servletResponse) -> chainInvoked.set(true));

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private static String validToken() {
        var signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));
        return Jwts.builder().issuer("uniflow-identity-service").subject("ada").issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000)).claim("userId", 7L)
                .claim("role", "STUDENT").signWith(signingKey).compact();
    }

    private static String expiredToken() {
        var signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));
        return Jwts.builder().issuer("uniflow-identity-service").subject("ada")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000)).claim("userId", 7L)
                .claim("role", "STUDENT").signWith(signingKey).compact();
    }
}