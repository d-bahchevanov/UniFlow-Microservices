package com.uniflow.profileservice.kafka.consumer;

import com.uniflow.profileservice.kafka.event.UserUpdateEvent;
import com.uniflow.profileservice.service.ProfileService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("Profile lifecycle Kafka consumers")
class UserLifecycleEventConsumersTest {
    @Mock
    private ProfileService profileService;
    @InjectMocks
    private UserUpdateEventConsumer updateConsumer;
    @InjectMocks
    private UserDeletedEventConsumer deletedConsumer;

    @Test
    @DisplayName("forwards user-updated event fields to profile service")
    void givenUserUpdateEvent_whenConsumed_thenDelegatesUpdate() {
        UserUpdateEvent event = new UserUpdateEvent(7L, "New", "Name");

        updateConsumer.consume(event);

        verify(profileService).updateOwnProfile(event);
    }

    @Test
    @DisplayName("forwards deleted user id to profile deletion")
    void givenUserId_whenDeletedEventConsumed_thenDelegatesDeletion() {
        deletedConsumer.consume(7L);

        verify(profileService).deleteProfile(7L);
    }
}