package com.uniflow.identity.client;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FeignConfigTest {
    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void forwardsIncomingAuthorizationHeaderToFeignRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer signed-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        RequestTemplate template = new RequestTemplate();

        new FeignConfig().requestInterceptor().apply(template);

        assertEquals("Bearer signed-token", template.headers().get("Authorization").iterator().next());
    }

    @Test
    void leavesFeignRequestUnchangedOutsideServletRequest() {
        RequestTemplate template = new RequestTemplate();

        new FeignConfig().requestInterceptor().apply(template);

        assertNull(template.headers().get("Authorization"));
    }
}