package com.uniflow.enrollservice.security;

import com.uniflow.enrollservice.controller.EnrollmentController;
import com.uniflow.enrollservice.security.config.SecurityFilterChainConfig;
import com.uniflow.enrollservice.security.jwt.JwtService;
import com.uniflow.enrollservice.service.EnrollmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.when;

@WebMvcTest(EnrollmentController.class)
@Import(SecurityFilterChainConfig.class)
class MethodSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EnrollmentService enrollmentService;

    @MockBean
    private JwtService jwtService;

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotApproveEnrollment() throws Exception {
        mockMvc.perform(put("/enrollment/approve").param("enrollmentId", "42"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void professorCanReachEnrollmentMutation() throws Exception {
        mockMvc.perform(put("/enrollment/approve").param("enrollmentId", "42"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void deniesProfessorWhoseFacultyDoesNotOwnEnrollment() throws Exception {
        when(enrollmentService.approveEnrollment(42L))
                .thenThrow(new AccessDeniedException("Enrollment is outside professor faculty"));

        mockMvc.perform(put("/enrollment/approve").param("enrollmentId", "42"))
                .andExpect(status().isForbidden());
    }
}