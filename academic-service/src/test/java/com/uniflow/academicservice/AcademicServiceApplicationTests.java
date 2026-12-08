package com.uniflow.academicservice;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Academic service bootstrap metadata")
class AcademicServiceApplicationTests {

    @Test
    @DisplayName("application declares Spring Boot and Feign client configuration without starting a context")
    void declaresApplicationAndFeignAnnotations() {
        assertTrue(AcademicServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
        assertTrue(AcademicServiceApplication.class.isAnnotationPresent(EnableFeignClients.class));
    }

}
