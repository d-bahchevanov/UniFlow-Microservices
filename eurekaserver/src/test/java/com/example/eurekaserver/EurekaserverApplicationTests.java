package com.example.eurekaserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

class EurekaserverApplicationTests {

    @Test
    void declaresSpringBootAndEurekaServerAnnotationsWithoutStartingAContext() {
        org.junit.jupiter.api.Assertions.assertTrue(
                EurekaserverApplication.class.isAnnotationPresent(SpringBootApplication.class));
        org.junit.jupiter.api.Assertions.assertTrue(
                EurekaserverApplication.class.isAnnotationPresent(EnableEurekaServer.class));
    }

}
