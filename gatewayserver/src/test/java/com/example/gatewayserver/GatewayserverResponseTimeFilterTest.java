package com.example.gatewayserver;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatewayserverResponseTimeFilterTest {
    @Test
    void setsOneMeasuredResponseTimeHeaderBeforeCommit() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/uniflow/profile/api/profiles/me").build());
        exchange.getResponse().getHeaders().add("X-Response-Time", "stale");
        GlobalFilter filter = new GatewayserverApplication().responseTimeFilter();

        filter.filter(exchange, currentExchange -> currentExchange.getResponse().setComplete()).block();

        assertEquals(1, exchange.getResponse().getHeaders().getValuesAsList("X-Response-Time").size());
        assertTrue(exchange.getResponse().getHeaders().getFirst("X-Response-Time").matches("\\d+ms"));
    }
}