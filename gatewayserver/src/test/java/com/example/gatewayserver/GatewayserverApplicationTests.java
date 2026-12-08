package com.example.gatewayserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

class GatewayserverApplicationTests {

    @Test
    void declaresSpringBootApplicationWithoutStartingAContext() {
        org.junit.jupiter.api.Assertions.assertTrue(
                GatewayserverApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }

}
