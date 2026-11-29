package com.uniflow.profileservice.kafka.consumer;

import com.uniflow.profileservice.kafka.event.UserUpdateEvent;
import com.uniflow.profileservice.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserUpdateEventConsumer {
    private final ProfileService profileService;
    @KafkaListener(topics = "user-updated", groupId = "profile-group")
    public void consume(UserUpdateEvent event) {
        profileService.updateOwnProfile(event);
    }
}
