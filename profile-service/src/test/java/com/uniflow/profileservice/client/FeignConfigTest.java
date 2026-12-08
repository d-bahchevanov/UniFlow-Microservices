package com.uniflow.profileservice.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@DisplayName("Feign Authorization forwarding")
class FeignConfigTest {
    private final RequestInterceptor requestInterceptor = new FeignConfig().requestInterceptor();

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("forwards the current request bearer token")
    void forwardsCurrentRequestBearerToken() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer profile-caller");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        RequestTemplate template = new RequestTemplate();

        requestInterceptor.apply(template);

        assertEquals("Bearer profile-caller", template.headers().get("Authorization").iterator().next());
    }

    @Test
    @DisplayName("does not reuse a previous user's token without a request context")
    void doesNotReusePreviousRequestTokenWithoutRequestContext() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer previous-user");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        requestInterceptor.apply(new RequestTemplate());
        RequestContextHolder.resetRequestAttributes();
        RequestTemplate nextTemplate = new RequestTemplate();

        requestInterceptor.apply(nextTemplate);

        assertFalse(nextTemplate.headers().containsKey("Authorization"));
    }

    @Test
    @DisplayName("does not add Authorization when the inbound request has no such header")
    void leavesAuthorizationAbsentWhenInboundRequestHasNoAuthorization() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        RequestTemplate template = new RequestTemplate();

        requestInterceptor.apply(template);

        assertFalse(template.headers().containsKey("Authorization"));
    }
}