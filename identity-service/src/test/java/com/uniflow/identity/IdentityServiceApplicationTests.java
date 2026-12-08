package com.uniflow.identity;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

class IdentityServiceApplicationTests {

    @Test
    void declaresApplicationAndFeignClientConfiguration() {
        org.junit.jupiter.api.Assertions.assertTrue(
                IdentityServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
        org.junit.jupiter.api.Assertions.assertTrue(
                IdentityServiceApplication.class.isAnnotationPresent(EnableFeignClients.class));
    }

}
