package com.uniflow.profileservice;

import com.uniflow.profileservice.enums.Role;
import com.uniflow.profileservice.kafka.event.UserRegisteredEvent;
import com.uniflow.profileservice.model.Profile;

public final class ProfileTestData {
    private ProfileTestData() {
    }

    public static UserRegisteredEvent registeredUserEvent() {
        return new UserRegisteredEvent(42L, "Ada", "Lovelace", "ada", "ada@example.com", Role.STUDENT);
    }

    public static Profile profile(Long userId, Role role) {
        String username = role == Role.ADMIN ? "root" : role == Role.PROFESSOR ? "professor" : "ada";
        return new Profile(userId, "First", "Last", username, username + "@example.com", role);
    }
}