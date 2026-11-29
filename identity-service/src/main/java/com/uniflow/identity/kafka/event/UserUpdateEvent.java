package com.uniflow.identity.kafka.event;

public record UserUpdateEvent(
        Long userId,
        String firstName,
        String lastName
) {
}
