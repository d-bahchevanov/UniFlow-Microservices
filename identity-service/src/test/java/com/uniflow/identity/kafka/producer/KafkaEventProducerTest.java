package com.uniflow.identity.kafka.producer;

import com.uniflow.identity.enums.Role;
import com.uniflow.identity.kafka.event.UserRegisteredEvent;
import com.uniflow.identity.kafka.event.UserUpdateEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class KafkaEventProducerTest {
    @Mock
    private KafkaTemplate<String, UserRegisteredEvent> registrationKafkaTemplate;
    @Mock
    private KafkaTemplate<String, Long> deletionKafkaTemplate;
    @Mock
    private KafkaTemplate<String, UserUpdateEvent> updateKafkaTemplate;
    private UserRegisteredEventProducer registrationProducer;
    private UserDeletedEventProducer deletionProducer;
    private UserUpdateEventProducer updateProducer;

    @BeforeEach
    void setUp() {
        registrationProducer = new UserRegisteredEventProducer(registrationKafkaTemplate);
        deletionProducer = new UserDeletedEventProducer(deletionKafkaTemplate);
        updateProducer = new UserUpdateEventProducer(updateKafkaTemplate);
    }

    @Test
    void registrationProducerSendsEventToCreatedTopicWithUserIdKey() {
        UserRegisteredEvent event = new UserRegisteredEvent(42L, "Ada", "Lovelace", "ada",
                "ada@example.com", Role.STUDENT);

        registrationProducer.sendUserRegisteredEvent(event);

        verify(registrationKafkaTemplate).send("user-created", "42", event);
    }

    @Test
    void deletionProducerSendsUserIdToDeletedTopic() {
        deletionProducer.sendUserDeletedEvent(42L);

        verify(deletionKafkaTemplate).send("user-deleted", "42", 42L);
    }

    @Test
    void updateProducerSendsChangedNamesToUpdatedTopic() {
        UserUpdateEvent event = new UserUpdateEvent(42L, "Augusta", "King");

        updateProducer.sendUserUpdateEvent(event);

        verify(updateKafkaTemplate).send("user-updated", "42", event);
    }

    @Test
    void registrationProducerLogsAndSuppressesSynchronousKafkaFailure() {
        UserRegisteredEvent event = new UserRegisteredEvent(42L, "Ada", "Lovelace", "ada",
                "ada@example.com", Role.STUDENT);
        doThrow(new IllegalStateException("broker unavailable"))
                .when(registrationKafkaTemplate).send("user-created", "42", event);

        assertDoesNotThrow(() -> registrationProducer.sendUserRegisteredEvent(event));
    }
}