package com.uniflow.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

class ConfigserverApplicationTests {

    @Test
    void declaresSpringBootAndConfigServerAnnotationsWithoutStartingAContext() {
        org.junit.jupiter.api.Assertions.assertTrue(
                ConfigserverApplication.class.isAnnotationPresent(SpringBootApplication.class));
        org.junit.jupiter.api.Assertions.assertTrue(
                ConfigserverApplication.class.isAnnotationPresent(EnableConfigServer.class));
    }

}
