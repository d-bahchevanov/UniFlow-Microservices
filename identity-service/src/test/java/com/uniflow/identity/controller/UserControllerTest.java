package com.uniflow.identity.controller;

import com.uniflow.identity.dto.LoginResponseDto;
import com.uniflow.identity.dto.ResponseUserDto;
import com.uniflow.identity.dto.UpdateProfileResponseDto;
import com.uniflow.identity.exception.domain.ExistingEmailException;
import com.uniflow.identity.exception.domain.ExistingUsernameException;
import com.uniflow.identity.exception.domain.SamePasswordException;
import com.uniflow.identity.exception.domain.UserNotFoundException;
import com.uniflow.identity.exception.domain.WrongPasswordException;
import com.uniflow.identity.exception.handler.GlobalExceptionHandler;
import com.uniflow.identity.services.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {
    @Mock
    private UserService userService;
    @InjectMocks
    private UserController userController;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(userController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createUserReturnsCreatedResponse() throws Exception {
        when(userService.createUser(any())).thenReturn(new ResponseUserDto("ada@example.com", "ada"));

        mockMvc.perform(post("/api/users/create")
                        .contentType(APPLICATION_JSON)
                        .content(validCreateRequest()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.username").value("ada"));

        verify(userService).createUser(any());
    }

    @Test
    void loginReturnsAcceptedResponseWithToken() throws Exception {
        when(userService.login(any())).thenReturn(new LoginResponseDto("signed.jwt.token"));

        mockMvc.perform(post("/api/users/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username":"ada","password":"password123"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.token").value("signed.jwt.token"));

        verify(userService).login(any());
    }

    @Test
    void loginRejectsInvalidRequestDtoBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/users/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username":" ","password":"short"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    void createUserRejectsInvalidRequestDtoBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/users/create")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"firstName":"Ada","lastName":"Lovelace","username":"ada","email":"not-an-email","password":"short","age":17,"phoneNumber":"123","role":"STUDENT"}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    void createUserMapsExistingUsernameToStandardBadRequestBody() throws Exception {
        when(userService.createUser(any())).thenThrow(new ExistingUsernameException("username already exists"));

        mockMvc.perform(post("/api/users/create")
                        .contentType(APPLICATION_JSON)
                        .content(validCreateRequest()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("username already exists"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @ParameterizedTest
    @EnumSource(GroupedBadRequestCase.class)
    void groupedDomainExceptionsMapToStandardBadRequestBody(GroupedBadRequestCase exceptionCase) throws Exception {
        String message = switch (exceptionCase) {
            case EXISTING_EMAIL -> "email already exists";
            case WRONG_PASSWORD -> "current password is incorrect";
            case SAME_PASSWORD -> "new password must differ";
        };
        switch (exceptionCase) {
            case EXISTING_EMAIL -> when(userService.createUser(any())).thenThrow(new ExistingEmailException(message));
            case WRONG_PASSWORD -> when(userService.updateOwnProfile(any())).thenThrow(new WrongPasswordException(message));
            case SAME_PASSWORD -> when(userService.updateOwnProfile(any())).thenThrow(new SamePasswordException(message));
        }

        var response = exceptionCase == GroupedBadRequestCase.EXISTING_EMAIL
                ? mockMvc.perform(post("/api/users/create").contentType(APPLICATION_JSON).content(validCreateRequest()))
                : mockMvc.perform(put("/api/users/me/update").contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"password\":\"newPassword123\"}"));

        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void getUserByIdMapsNotFoundToStandardNotFoundBody() throws Exception {
        when(userService.getUserById(404L)).thenThrow(new UserNotFoundException("No user with this ID"));

        mockMvc.perform(get("/api/users/get/id/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No user with this ID"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void getUserByUsernameReturnsOkAndMapsResponse() throws Exception {
        when(userService.getUserByUsername("ada")).thenReturn(new ResponseUserDto("ada@example.com", "ada"));

        mockMvc.perform(get("/api/users/get/username/ada"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ada"));

        verify(userService).getUserByUsername("ada");
    }

    @Test
    void listUsersReturnsOkWithListBody() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of(new ResponseUserDto("ada@example.com", "ada")));

        mockMvc.perform(get("/api/users/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("ada@example.com"));
    }

    @Test
    void updateOwnProfileReturnsOkWithUpdateResponse() throws Exception {
        when(userService.updateOwnProfile(any())).thenReturn(
                new UpdateProfileResponseDto("Ada", "Lovelace", "Password has not been changed.", "1234567890"));

        mockMvc.perform(put("/api/users/me/update")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"firstName":"Ada","lastName":"Lovelace"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.message").value("Password has not been changed."));
    }

    @Test
    void deleteUserByIdReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/users/delete/id/42"))
                .andExpect(status().isNoContent());

        verify(userService).deleteUser(42L);
    }

    @Test
    void deleteUserByUsernameReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/users/delete/username/ada"))
                .andExpect(status().isNoContent());

        verify(userService).deleteUserByUsername("ada");
    }

    private static String validCreateRequest() {
        return """
                {"firstName":"Ada","lastName":"Lovelace","username":"ada", "email":"ada@example.com", "password":"password123", "age":30,"phoneNumber":"1234567890","role":"STUDENT"}
                """;
    }

    private enum GroupedBadRequestCase {
        EXISTING_EMAIL,
        WRONG_PASSWORD,
        SAME_PASSWORD
    }
}