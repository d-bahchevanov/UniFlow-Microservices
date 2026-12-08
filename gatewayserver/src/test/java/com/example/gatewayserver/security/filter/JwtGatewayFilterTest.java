package com.example.gatewayserver.security.filter;

import com.example.gatewayserver.security.jwt.JwtProperties;
import com.example.gatewayserver.security.jwt.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtGatewayFilterTest {
    private static final String ISSUER = "uniflow-identity-service";
    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    private JwtGatewayFilter filter;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecretKey(SECRET);
        properties.setIssuer(ISSUER);
        filter = new JwtGatewayFilter(new JwtService(properties));
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
    }

    @Test
    void stripsForgedIdentityHeadersAndContinuesPublicLoginRequest() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/uniflow/identity/api/users/auth/login")
                .header("X-User-Id", "999")
                .header("X-Username", "forged")
                .header("X-User-Role", "ADMIN")
                .header("X-User-Custom", "untrusted")
                .build();
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        GatewayFilterChain chain = exchange -> {
            forwardedExchange.set(exchange);
            return Mono.empty();
        };

        filter.filter(MockServerWebExchange.from(request), chain).block();

        assertEquals("/uniflow/identity/api/users/auth/login", forwardedExchange.get().getRequest().getURI().getPath());
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-Username"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Role"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Custom"));
    }

    @Test
    void forwardsProtectedRequestWithoutAuthorizationHeaderForDownstreamAuthentication() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/uniflow/profile/api/profiles/me")
                .header("X-User-Id", "999")
                .header("X-User-Role", "ADMIN")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        AtomicBoolean chainInvoked = new AtomicBoolean();
        GatewayFilterChain chain = forwarded -> {
            forwardedExchange.set(forwarded);
            chainInvoked.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertTrue(chainInvoked.get());
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("Authorization"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Role"));
        assertNotEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void rejectsMalformedBearerTokenWithoutCallingDownstream() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/uniflow/profile/api/profiles/me")
                .header("Authorization", "Bearer malformed")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean chainInvoked = new AtomicBoolean();
        GatewayFilterChain chain = forwarded -> {
            chainInvoked.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertFalse(chainInvoked.get());
    }

    @Test
    void forwardsValidBearerTokenWithoutIdentityHeaders() {
        String token = Jwts.builder().issuer(ISSUER).subject("test-user").issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(60))).claim("userId", 1L).claim("role", "STUDENT")
                .signWith(signingKey, Jwts.SIG.HS256).compact();
        MockServerHttpRequest request = MockServerHttpRequest.get("/uniflow/enroll/enrollment/enroll")
                .header("Authorization", "Bearer " + token)
                .header("X-User-Id", "999")
                .header("X-User-Role", "ADMIN")
                .build();
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        GatewayFilterChain chain = exchange -> {
            forwardedExchange.set(exchange);
            return Mono.empty();
        };

        filter.filter(MockServerWebExchange.from(request), chain).block();

        assertEquals("Bearer " + token, forwardedExchange.get().getRequest().getHeaders().getFirst("Authorization"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertNull(forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Role"));
    }
}