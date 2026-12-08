package com.uniflow.profileservice.kafka.consumer;

import com.uniflow.profileservice.ProfileTestData;
import com.uniflow.profileservice.kafka.event.UserRegisteredEvent;
import com.uniflow.profileservice.service.ProfileService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("User registration Kafka consumer")
class UserRegisteredEventConsumerTest {
    @Mock
    private ProfileService profileService;
    @InjectMocks
    private UserRegisteredEventConsumer consumer;

    @Test
    @DisplayName("delegates each registration event to profile creation")
    void givenRegistrationEvent_whenConsumed_thenDelegatesToProfileService() {
        UserRegisteredEvent event = ProfileTestData.registeredUserEvent();

        consumer.consume(event);

        verify(profileService).createProfile(event);
    }
}