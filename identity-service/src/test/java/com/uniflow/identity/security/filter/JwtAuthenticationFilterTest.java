package com.uniflow.identity.security.filter;

import com.uniflow.identity.security.jwt.JwtProperties;
import com.uniflow.identity.security.jwt.service.JwtService;
import com.uniflow.identity.services.UserService;
import io.jsonwebtoken.Claims;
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
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsMalformedBearerTokenAndContinuesChain() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        UserService userService = mock(UserService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(new JwtService(properties), userService);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("stale-user", null, java.util.List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer malformed");
        AtomicBoolean chainInvoked = new AtomicBoolean();
        FilterChain chain = (servletRequest, servletResponse) -> chainInvoked.set(true);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(userService);
    }

    @Test
    void setsSecurityContextForValidBearerToken() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        UserService userService = mock(UserService.class);
        Claims claims = mock(Claims.class);
        UserDetails userDetails = User.withUsername("ada").password("hash").authorities("ROLE_STUDENT").build();
        when(jwtService.parseToken("valid-token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("ada");
        when(userService.loadUserByUsername("ada")).thenReturn(userDetails);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid-token");

        filter.doFilter(request, new MockHttpServletResponse(), (servletRequest, servletResponse) -> {});

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertTrue(authentication.isAuthenticated());
        assertEquals(userDetails, authentication.getPrincipal());
        assertEquals("ROLE_STUDENT", authentication.getAuthorities().iterator().next().getAuthority());
        verify(userService).loadUserByUsername("ada");
    }

    @Test
    void missingAuthorizationHeaderContinuesWithoutLoadingUser() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        UserService userService = mock(UserService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(request, new MockHttpServletResponse(),
                (servletRequest, servletResponse) -> chainInvoked.set(true));

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtService, userService);
    }

    @Test
    void expiredBearerTokenClearsAuthenticationAndContinuesChain() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(new JwtService(properties), mock(UserService.class));
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        String expiredToken = Jwts.builder().issuer(properties.getIssuer()).subject("ada")
                .issuedAt(new Date(System.currentTimeMillis() - 2_000))
                .expiration(new Date(System.currentTimeMillis() - 1_000)).claim("userId", 42L)
                .claim("role", "STUDENT").signWith(key, Jwts.SIG.HS256).compact();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("stale-user", null, java.util.List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + expiredToken);
        AtomicBoolean chainInvoked = new AtomicBoolean();

        filter.doFilter(request, new MockHttpServletResponse(),
                (servletRequest, servletResponse) -> chainInvoked.set(true));

        assertTrue(chainInvoked.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}