package com.uniflow.academicservice.security;

import com.uniflow.academicservice.controller.FacultyController;
import com.uniflow.academicservice.controller.SpecializationController;
import com.uniflow.academicservice.security.config.SecurityFilterChainConfig;
import com.uniflow.academicservice.security.jwt.JwtService;
import com.uniflow.academicservice.service.FacultyService;
import com.uniflow.academicservice.service.SpecializationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {FacultyController.class, SpecializationController.class})
@Import(SecurityFilterChainConfig.class)
class MethodSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FacultyService facultyService;

    @MockBean
    private SpecializationService specializationService;

    @MockBean
    private JwtService jwtService;

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotDeleteFaculty() throws Exception {
        mockMvc.perform(delete("/faculty/delete/Science"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanDeleteSpecialization() throws Exception {
        mockMvc.perform(delete("/specialization/delete/Engineering"))
                .andExpect(status().isNoContent());

        verify(specializationService).deleteSpecialization("Engineering");
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCanResolveFacultyIdForEnrollment() throws Exception {
        when(facultyService.getFacultyIdByName("Science")).thenReturn(1L);

        mockMvc.perform(get("/faculty/internal/get/name/Science"))
                .andExpect(status().isOk());

        verify(facultyService).getFacultyIdByName("Science");
    }
}