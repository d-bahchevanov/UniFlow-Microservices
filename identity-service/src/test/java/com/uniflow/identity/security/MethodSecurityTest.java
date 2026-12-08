package com.uniflow.identity.security;

import com.uniflow.identity.controller.UserController;
import com.uniflow.identity.dto.LoginResponseDto;
import com.uniflow.identity.security.config.SecurityFilterChainConfig;
import com.uniflow.identity.security.jwt.service.JwtService;
import com.uniflow.identity.services.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(SecurityFilterChainConfig.class)
class MethodSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtService jwtService;

    @Test
    @WithAnonymousUser
    void anonymousCannotListUsers() throws Exception {
        mockMvc.perform(get("/api/users/list"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotListUsers() throws Exception {
        mockMvc.perform(get("/api/users/list"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanListUsers() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of());

        mockMvc.perform(get("/api/users/list"))
                .andExpect(status().isOk());
    }

    @Test
    @WithAnonymousUser
    void anonymousCanAccessPublicLoginRoute() throws Exception {
        when(userService.login(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new LoginResponseDto("signed.jwt.token"));

        mockMvc.perform(post("/api/users/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"username":"ada","password":"password123"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.token").value("signed.jwt.token"));
    }
}