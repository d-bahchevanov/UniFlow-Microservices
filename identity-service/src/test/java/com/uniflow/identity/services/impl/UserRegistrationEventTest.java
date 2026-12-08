package com.uniflow.identity.services.impl;

import com.uniflow.identity.dto.CreateRequestUserDto;
import com.uniflow.identity.enums.Role;
import com.uniflow.identity.kafka.event.UserRegisteredEvent;
import com.uniflow.identity.kafka.producer.UserDeletedEventProducer;
import com.uniflow.identity.kafka.producer.UserRegisteredEventProducer;
import com.uniflow.identity.kafka.producer.UserUpdateEventProducer;
import com.uniflow.identity.model.User;
import com.uniflow.identity.repository.UserRepository;
import com.uniflow.identity.security.jwt.service.JwtService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.inOrder;

class UserRegistrationEventTest {
    @ParameterizedTest
    @EnumSource(Role.class)
    void createsEncodedUserAndPublishesRegistrationEventAfterPersistingUser(Role role) {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        UserRegisteredEventProducer registeredEventProducer = mock(UserRegisteredEventProducer.class);
        UserServiceImpl userService = new UserServiceImpl(userRepository, passwordEncoder, mock(JwtService.class),
                registeredEventProducer, mock(UserDeletedEventProducer.class), mock(UserUpdateEventProducer.class));
        CreateRequestUserDto request = new CreateRequestUserDto(
                "Ada", "Lovelace", "ada", "ada@example.com", "password123", 30, "1234567890", role);
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userRepository.existsByUsername(request.getUsername())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded-password");
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 42L);
            return user;
        }).when(userRepository).save(any(User.class));

        var response = userService.createUser(request);

        var savedUserCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUserCaptor.capture());
        var eventCaptor = org.mockito.ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(registeredEventProducer).sendUserRegisteredEvent(eventCaptor.capture());
        assertEquals("ada@example.com", response.getEmail());
        assertEquals("ada", response.getUsername());
        assertEquals(42L, eventCaptor.getValue().userId());
        assertEquals("Ada", eventCaptor.getValue().firstName());
        assertEquals("Lovelace", eventCaptor.getValue().lastName());
        assertEquals("ada", eventCaptor.getValue().username());
        assertEquals("ada@example.com", eventCaptor.getValue().email());
        assertEquals("encoded-password", savedUserCaptor.getValue().getPassword());
        assertEquals(role, savedUserCaptor.getValue().getRole());
        assertEquals(role, eventCaptor.getValue().role());
        var calls = inOrder(passwordEncoder, userRepository, registeredEventProducer);
        calls.verify(passwordEncoder).encode(request.getPassword());
        calls.verify(userRepository).save(any(User.class));
        calls.verify(registeredEventProducer).sendUserRegisteredEvent(any(UserRegisteredEvent.class));
    }
}