package com.uniflow.profileservice.controller;

import com.uniflow.profileservice.dto.profile.response.AdminProfileResponseDto;
import com.uniflow.profileservice.dto.profile.response.ProfessorFacultyContextDto;
import com.uniflow.profileservice.dto.profile.response.StudentAcademicInfoDto;
import com.uniflow.profileservice.dto.profile.response.StudentProfileResponseDto;
import com.uniflow.profileservice.dto.update.response.AdminUpdateResponseDto;
import com.uniflow.profileservice.enums.AcademicTitle;
import com.uniflow.profileservice.enums.Role;
import com.uniflow.profileservice.exception.domain.AccessDeniedException;
import com.uniflow.profileservice.exception.domain.ProfileAlreadyExistException;
import com.uniflow.profileservice.exception.domain.ProfileNotFoundException;
import com.uniflow.profileservice.exception.handler.GlobalExceptionHandler;
import com.uniflow.profileservice.service.ProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Profile REST controller routes and exception mapping")
class ProfileControllerTest {
    @Mock
    private ProfileService profileService;
    @InjectMocks
    private ProfileController profileController;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(profileController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("routes own-profile requests to the profile service")
    void givenOwnProfileRequest_whenViewed_thenReturnsProfileDto() throws Exception {
        when(profileService.viewProfile()).thenReturn(new AdminProfileResponseDto("root", "Ada", "Lovelace", Role.ADMIN));

        mockMvc.perform(get("/api/profiles/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("root"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        verify(profileService).viewProfile();
    }

    @Test
    @DisplayName("routes faculty-context requests to the profile service")
    void givenFacultyContextRequest_whenViewed_thenReturnsFacultyContextDto() throws Exception {
        when(profileService.getProfessorFacultyContext()).thenReturn(new ProfessorFacultyContextDto(8L));

        mockMvc.perform(get("/api/profiles/me/faculty-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facultyId").value(8));

        verify(profileService).getProfessorFacultyContext();
    }

    @Test
    @DisplayName("routes student academic-info requests to the profile service")
    void givenStudentAcademicInfoRequest_whenViewed_thenReturnsAcademicInfoDto() throws Exception {
        when(profileService.getStudentAcademicInfo()).thenReturn(new StudentAcademicInfoDto("Mathematics", 3));

        mockMvc.perform(get("/api/profiles/academic-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.specializationName").value("Mathematics"))
                .andExpect(jsonPath("$.yearOfStudy").value(3));

        verify(profileService).getStudentAcademicInfo();
    }

    @Test
    @DisplayName("routes username lookup requests to the profile service")
    void givenUsernameLookupRequest_whenInvoked_thenReturnsMatchingProfile() throws Exception {
        when(profileService.viewProfileByUsername("ada"))
                .thenReturn(new StudentProfileResponseDto(42L, "ada", "Ada", "Lovelace", "Science", "Math", 2,
                        Role.STUDENT, AcademicTitle.BACHELOR));

        mockMvc.perform(get("/api/profiles/profile/ada"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(42));

        verify(profileService).viewProfileByUsername("ada");
    }

    @Test
    @DisplayName("routes student-search requests to the profile service")
    void givenStudentSearchRequest_whenInvoked_thenReturnsStudentProfiles() throws Exception {
        when(profileService.viewStudentProfile(any())).thenReturn(List.of());

        mockMvc.perform(get("/api/profiles/search/student").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(profileService).viewStudentProfile(any());
    }

    @Test
    @DisplayName("routes professor-search requests to the profile service")
    void givenProfessorSearchRequest_whenInvoked_thenReturnsProfessorProfiles() throws Exception {
        when(profileService.viewProfessorProfile(any())).thenReturn(List.of());

        mockMvc.perform(get("/api/profiles/search/professor").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(profileService).viewProfessorProfile(any());
    }

    @Test
    @DisplayName("routes admin profile updates and returns the mapped response")
    void givenAdminUpdateRequest_whenInvoked_thenReturnsUpdatedProfile() throws Exception {
        when(profileService.updateProfileByAdmin(any(), any()))
                .thenReturn(new AdminUpdateResponseDto(8L, 12L, 2, AcademicTitle.BACHELOR));

        mockMvc.perform(put("/api/profiles/profile/update/ada")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyName\":\"Science\",\"specializationName\":\"Math\",\"yearOfStudy\":2,\"academicTitle\":\"BACHELOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facultyId").value(8))
                .andExpect(jsonPath("$.specializationId").value(12));

        verify(profileService).updateProfileByAdmin(any(), any());
    }

    @Test
    @DisplayName("routes profile deletion and returns no content")
    void givenProfileDeleteRequest_whenInvoked_thenReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/profiles/delete/42"))
                .andExpect(status().isNoContent());

        verify(profileService).deleteProfile(42L);
    }

    @Test
    @DisplayName("rejects admin update DTOs outside year-of-study constraints")
    void givenInvalidYearOfStudy_whenUpdatingProfile_thenReturnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/profiles/profile/update/ada")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearOfStudy\":7}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("maps not-found exceptions to a standardized 404 error body")
    void givenMissingProfile_whenLookedUp_thenReturnsStandardErrorResponse() throws Exception {
        when(profileService.viewProfileByUsername("missing"))
                .thenThrow(new ProfileNotFoundException("Profile not found"));

        mockMvc.perform(get("/api/profiles/profile/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Profile not found"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("maps access-denied exceptions to a standardized 403 error body")
    void givenForbiddenProfileRequest_whenHandled_thenReturnsForbiddenErrorPayload() throws Exception {
        when(profileService.viewProfile()).thenThrow(new AccessDeniedException("Access denied"));

        mockMvc.perform(get("/api/profiles/me"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("maps duplicate-profile exceptions to a standardized 400 error body")
    void givenDuplicateProfileRequest_whenHandled_thenReturnsBadRequestErrorPayload() throws Exception {
        when(profileService.viewProfileByUsername("duplicate"))
                .thenThrow(new ProfileAlreadyExistException("Profile already exists"));

        mockMvc.perform(get("/api/profiles/profile/duplicate"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Profile already exists"));
    }
}