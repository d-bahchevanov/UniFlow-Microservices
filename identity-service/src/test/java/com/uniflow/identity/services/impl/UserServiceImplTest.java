package com.uniflow.identity.services.impl;

import com.uniflow.identity.dto.CreateRequestUserDto;
import com.uniflow.identity.dto.LoginRequestUserDto;
import com.uniflow.identity.dto.UpdateProfileRequestDto;
import com.uniflow.identity.enums.Role;
import com.uniflow.identity.exception.domain.ExistingEmailException;
import com.uniflow.identity.exception.domain.ExistingUsernameException;
import com.uniflow.identity.exception.domain.UserNotFoundException;
import com.uniflow.identity.exception.domain.WrongPasswordException;
import com.uniflow.identity.kafka.event.UserUpdateEvent;
import com.uniflow.identity.kafka.producer.UserDeletedEventProducer;
import com.uniflow.identity.kafka.producer.UserRegisteredEventProducer;
import com.uniflow.identity.kafka.producer.UserUpdateEventProducer;
import com.uniflow.identity.model.User;
import com.uniflow.identity.repository.UserRepository;
import com.uniflow.identity.security.jwt.service.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private UserRegisteredEventProducer registrationProducer;
    @Mock
    private UserDeletedEventProducer deletedEventProducer;
    @Mock
    private UserUpdateEventProducer updateEventProducer;
    @InjectMocks
    private UserServiceImpl userService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createUserRejectsAnExistingEmailBeforeEncodingOrSaving() {
        CreateRequestUserDto request = createRequest();
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);

        assertThrows(ExistingEmailException.class, () -> userService.createUser(request));

        verify(userRepository, never()).existsByUsername(any());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder, registrationProducer);
    }

    @Test
    void createUserRejectsAnExistingUsernameBeforeEncodingOrSaving() {
        CreateRequestUserDto request = createRequest();
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userRepository.existsByUsername(request.getUsername())).thenReturn(true);

        assertThrows(ExistingUsernameException.class, () -> userService.createUser(request));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder, registrationProducer);
    }

    @Test
    void createUserPropagatesRegistrationProducerFailureAfterSaving() {
        CreateRequestUserDto request = createRequest();
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userRepository.existsByUsername(request.getUsername())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encoded-password");
        doThrow(new IllegalStateException("producer unavailable"))
                .when(registrationProducer).sendUserRegisteredEvent(any());

        assertThrows(IllegalStateException.class, () -> userService.createUser(request));

        verify(userRepository).save(any(User.class));
        verify(registrationProducer).sendUserRegisteredEvent(any());
    }

    @Test
    void loginReturnsGeneratedSignedTokenForMatchingCredentials() {
        User user = user();
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "stored-hash")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("signed.jwt.token");

        var response = userService.login(new LoginRequestUserDto("ada", "password123"));

        assertEquals("signed.jwt.token", response.getToken());
        verify(jwtService).generateToken(user);
    }

    @Test
    void loginRejectsUnknownUsernameWithoutCheckingPassword() {
        when(userRepository.findUserByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> userService.login(new LoginRequestUserDto("missing", "password123")));

        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void loginRejectsWrongPasswordWithoutGeneratingToken() {
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("incorrect", "stored-hash")).thenReturn(false);

        assertThrows(WrongPasswordException.class,
                () -> userService.login(new LoginRequestUserDto("ada", "incorrect")));

        verifyNoInteractions(jwtService);
    }

    @Test
    void getUserByIdMapsTheStoredUserToResponseDto() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user()));

        var response = userService.getUserById(42L);

        assertEquals("ada@example.com", response.getEmail());
        assertEquals("ada", response.getUsername());
    }

    @Test
    void getUserByIdThrowsWhenTheUserDoesNotExist() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.getUserById(404L));
    }

    @Test
    void getUserByUsernameMapsTheStoredUserToResponseDto() {
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user()));

        var response = userService.getUserByUsername("ada");

        assertEquals("ada@example.com", response.getEmail());
        assertEquals("ada", response.getUsername());
    }

    @Test
    void getAllUsersMapsEveryRepositoryResult() {
        User secondUser = new User("Grace", "Hopper", "grace@example.com", "grace", "hash", 35,
                "9876543210", Role.PROFESSOR);
        when(userRepository.findAll()).thenReturn(List.of(user(), secondUser));

        var response = userService.getAllUsers();

        assertEquals(2, response.size());
        assertEquals("ada", response.get(0).getUsername());
        assertEquals("grace@example.com", response.get(1).getEmail());
    }

    @Test
    void deleteUserByIdRemovesTheUserAndPublishesItsId() {
        when(userRepository.existsById(42L)).thenReturn(true);

        userService.deleteUser(42L);

        verify(userRepository).deleteUserById(42L);
        verify(deletedEventProducer).sendUserDeletedEvent(42L);
    }

    @Test
    void deleteUserByIdRejectsMissingUserWithoutPublishingEvent() {
        when(userRepository.existsById(404L)).thenReturn(false);

        assertThrows(UserNotFoundException.class, () -> userService.deleteUser(404L));

        verify(userRepository, never()).deleteUserById(any());
        verifyNoInteractions(deletedEventProducer);
    }

    @Test
    void deleteUserByUsernamePublishesTheDeletedUsersId() {
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user()));

        userService.deleteUserByUsername("ada");

        verify(userRepository).deleteUserByUsername("ada");
        verify(deletedEventProducer).sendUserDeletedEvent(42L);
    }

    @Test
    void deleteUserByUsernameRejectsUnknownUserWithoutDeleting() {
        when(userRepository.findUserByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.deleteUserByUsername("missing"));

        verify(userRepository, never()).deleteUserByUsername(any());
        verifyNoInteractions(deletedEventProducer);
    }

    @Test
    void updateOwnProfileSavesChangedNamesAndPublishesUpdateEvent() {
        User user = user();
        authenticateAs("ada");
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user));

        var response = userService.updateOwnProfile(new UpdateProfileRequestDto("Augusta", "King", null, null));

        assertEquals("Augusta", response.getFirstName());
        assertEquals("King", response.getLastName());
        assertEquals("Password has not been changed.", response.getMessage());
        ArgumentCaptor<UserUpdateEvent> eventCaptor = ArgumentCaptor.forClass(UserUpdateEvent.class);
        verify(updateEventProducer).sendUserUpdateEvent(eventCaptor.capture());
        assertEquals(new UserUpdateEvent(42L, "Augusta", "King"), eventCaptor.getValue());
        verify(userRepository).save(user);
    }

    @Test
    void updateOwnProfileCanChangePasswordAndPhoneWithoutPublishingNameEvent() {
        User user = user();
        authenticateAs("ada");
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("new-password", "stored-hash")).thenReturn(false);
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");

        var response = userService.updateOwnProfile(
                new UpdateProfileRequestDto(null, null, "new-password", "0987654321"));

        assertEquals("Password has been changed.", response.getMessage());
        assertEquals("0987654321", response.getPhoneNumber());
        assertEquals("new-hash", user.getPassword());
        verify(userRepository).save(user);
        verify(updateEventProducer, never()).sendUserUpdateEvent(any());
    }

    @Test
    void updateOwnProfileDoesNotSaveWhenEverySuppliedValueIsUnchanged() {
        User user = user();
        authenticateAs("ada");
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("stored-hash", "stored-hash")).thenReturn(true);

        var response = userService.updateOwnProfile(
                new UpdateProfileRequestDto("Ada", "Lovelace", "stored-hash", "1234567890"));

        assertEquals("No change", response.getFirstName());
        assertEquals("No change", response.getLastName());
        assertEquals("No change", response.getMessage());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(updateEventProducer);
    }

    @Test
    void updateOwnProfileRejectsAnUnknownAuthenticatedUser() {
        authenticateAs("missing");
        when(userRepository.findUserByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> userService.updateOwnProfile(new UpdateProfileRequestDto("New", null, null, null)));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(updateEventProducer);
    }

    @Test
    void loadUserByUsernameCreatesRoleAuthorityFromStoredUser() {
        when(userRepository.findUserByUsername("ada")).thenReturn(Optional.of(user()));

        UserDetails details = userService.loadUserByUsername("ada");

        assertEquals("ada", details.getUsername());
        assertEquals("stored-hash", details.getPassword());
        assertTrue(details.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_STUDENT")));
    }

    @Test
    void loadUserByUsernameThrowsWhenNoMatchingUserExists() {
        when(userRepository.findUserByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.loadUserByUsername("missing"));
    }

    private static CreateRequestUserDto createRequest() {
        return new CreateRequestUserDto("Ada", "Lovelace", "ada", "ada@example.com", "password123", 30,
                "1234567890", Role.STUDENT);
    }

    private static User user() {
        User user = new User("Ada", "Lovelace", "ada@example.com", "ada", "stored-hash", 30,
                "1234567890", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", 42L);
        return user;
    }

    private static void authenticateAs(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(username, null, List.of()));
    }
}