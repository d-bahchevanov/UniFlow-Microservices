package com.uniflow.profileservice.security;

import com.uniflow.profileservice.controller.ProfileController;
import com.uniflow.profileservice.dto.profile.request.ProfileRequestDto;
import com.uniflow.profileservice.dto.profile.response.ProfessorFacultyContextDto;
import com.uniflow.profileservice.security.config.SecurityFilterChainConfig;
import com.uniflow.profileservice.security.jwt.JwtService;
import com.uniflow.profileservice.service.ProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProfileController.class)
@Import(SecurityFilterChainConfig.class)
@ImportAutoConfiguration(exclude = UserDetailsServiceAutoConfiguration.class)
class MethodSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProfileService profileService;

    @MockBean
    private JwtService jwtService;

    @Test
    void unauthenticatedUserCannotSearchStudentProfiles() throws Exception {
        mockMvc.perform(get("/profiles/search/student")
                        .contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\"}"))
                .andExpect(status().isForbidden());

        verify(profileService, never()).viewStudentProfile(any(ProfileRequestDto.class));
    }

    @Test
    void unauthenticatedUserCannotSearchProfessorProfiles() throws Exception {
        mockMvc.perform(get("/profiles/search/professor")
                        .contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\"}"))
                .andExpect(status().isForbidden());

        verify(profileService, never()).viewProfessorProfile(any(ProfileRequestDto.class));
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCanSearchStudentProfiles() throws Exception {
        when(profileService.viewStudentProfile(any(ProfileRequestDto.class))).thenReturn(List.of());

        mockMvc.perform(get("/profiles/search/student")
                        .contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\"}"))
                .andExpect(status().isOk());

        verify(profileService).viewStudentProfile(any(ProfileRequestDto.class));
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCanSearchProfessorProfiles() throws Exception {
        when(profileService.viewProfessorProfile(any(ProfileRequestDto.class))).thenReturn(List.of());

        mockMvc.perform(get("/profiles/search/professor")
                        .contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\"}"))
                .andExpect(status().isOk());

        verify(profileService).viewProfessorProfile(any(ProfileRequestDto.class));
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void professorCanSearchStudentRoster() throws Exception {
        when(profileService.viewStudentProfile(any(ProfileRequestDto.class))).thenReturn(List.of());

        mockMvc.perform(get("/profiles/search/student")
                        .contentType(APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\"}"))
                .andExpect(status().isOk());

        verify(profileService).viewStudentProfile(any(ProfileRequestDto.class));
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void professorReceivesOnlyFacultyContext() throws Exception {
        when(profileService.getProfessorFacultyContext()).thenReturn(new ProfessorFacultyContextDto(12L));

        mockMvc.perform(get("/profiles/me/faculty-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facultyId").value(12))
                .andExpect(jsonPath("$.username").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotReadProfessorFacultyContext() throws Exception {
        mockMvc.perform(get("/profiles/me/faculty-context"))
                .andExpect(status().isForbidden());
    }
}