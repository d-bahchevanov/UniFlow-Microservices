package com.uniflow.enrollservice;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Enrollment service bootstrap metadata")
class EnrollServiceApplicationTests {

    @Test
    @DisplayName("declares Spring Boot and Feign configuration without starting a context")
    void declaresApplicationAndFeignAnnotations() {
        assertTrue(EnrollServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
        assertTrue(EnrollServiceApplication.class.isAnnotationPresent(EnableFeignClients.class));
    }

}
