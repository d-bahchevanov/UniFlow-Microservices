package com.uniflow.identity.kafka.producer;

import com.uniflow.identity.kafka.event.UserRegisteredEvent;
import com.uniflow.identity.kafka.event.UserUpdateEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserUpdateEventProducer {
    private final KafkaTemplate<String, UserUpdateEvent> kafkaTemplate;
    public void sendUserUpdateEvent(UserUpdateEvent event) {
        log.info("Publishing user updated event for userId: {}", event.userId());
        try {
            kafkaTemplate.send("user-updated", event.userId().toString(), event);
        } catch (Exception e) {
            log.error("Failed to send Kafka message for user: {}", event.userId(), e);
        }
    }
}
