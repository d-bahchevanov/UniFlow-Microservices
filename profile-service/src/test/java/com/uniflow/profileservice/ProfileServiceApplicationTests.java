package com.uniflow.profileservice;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Profile service bootstrap metadata")
class ProfileServiceApplicationTests {

    @Test
    @DisplayName("declares Spring Boot and Feign configuration without starting a context")
    void declaresApplicationAndFeignAnnotations() {
        assertTrue(ProfileServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
        assertTrue(ProfileServiceApplication.class.isAnnotationPresent(EnableFeignClients.class));
    }

}
