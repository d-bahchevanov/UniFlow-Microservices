package com.uniflow.identity.config;

import com.uniflow.identity.dto.CreateRequestUserDto;
import com.uniflow.identity.enums.Role;
import com.uniflow.identity.repository.UserRepository;
import com.uniflow.identity.services.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapSeederTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserService userService;
    @InjectMocks
    private AdminBootstrapSeeder seeder;

    @Test
    void doesNotSeedWhenCredentialsAreBlank() {
        configureCredentials("", "secret");

        seeder.run(null);

        verifyNoInteractions(userRepository, userService);
    }

    @Test
    void doesNotSeedWhenAnAdministratorAlreadyExists() {
        configureCredentials("system-admin", "secret");
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(true);

        seeder.run(null);

        verify(userRepository).existsByRole(Role.ADMIN);
        verifyNoInteractions(userService);
    }

    @Test
    void seedsConfiguredAdministratorWhenNoneExists() {
        configureCredentials("system-admin", "secret");
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);

        seeder.run(null);

        ArgumentCaptor<CreateRequestUserDto> requestCaptor = ArgumentCaptor.forClass(CreateRequestUserDto.class);
        verify(userService).createUser(requestCaptor.capture());
        assertEquals("system-admin", requestCaptor.getValue().getUsername());
        assertEquals("secret", requestCaptor.getValue().getPassword());
        assertEquals(Role.ADMIN, requestCaptor.getValue().getRole());
    }

    private void configureCredentials(String username, String password) {
        ReflectionTestUtils.setField(seeder, "adminUsername", username);
        ReflectionTestUtils.setField(seeder, "adminPassword", password);
    }
}