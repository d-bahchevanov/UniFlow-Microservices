package com.uniflow.profileservice.kafka.event;

public record UserUpdateEvent(
        Long userId,
        String firstName,
        String lastName
) {
}
