package com.uniflow.enrollservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniflow.enrollservice.dto.EnrollmentRequestDto;
import com.uniflow.enrollservice.dto.EnrollmentResponseDto;
import com.uniflow.enrollservice.dto.EnrollmentStatusMessageDto;
import com.uniflow.enrollservice.dto.PointsMsgDto;
import com.uniflow.enrollservice.dto.client.SubjectInfoDto;
import com.uniflow.enrollservice.enums.EnrollmentStatus;
import com.uniflow.enrollservice.service.EnrollmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Enrollment controller HTTP routes")
class EnrollmentControllerTest {
    @Mock
    private EnrollmentService enrollmentService;
    @InjectMocks
    private EnrollmentController enrollmentController;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(enrollmentController).build();
    }

    @Test
    @DisplayName("creates a student enrollment and returns HTTP 201")
    void givenEnrollmentRequest_whenEnrolling_thenReturnsCreatedResponse() throws Exception {
        when(enrollmentService.enrollStudent(org.mockito.ArgumentMatchers.any(EnrollmentRequestDto.class)))
                .thenReturn(new EnrollmentResponseDto(7L, "Science", "Math", "Algebra", 2,
                        EnrollmentStatus.PENDING));

        mockMvc.perform(post("/enrollment/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("subjectName", "Algebra"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value(7))
                .andExpect(jsonPath("$.subjectName").value("Algebra"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        ArgumentCaptor<EnrollmentRequestDto> requestCaptor = ArgumentCaptor.forClass(EnrollmentRequestDto.class);
        verify(enrollmentService).enrollStudent(requestCaptor.capture());
        assertEquals("Algebra", requestCaptor.getValue().getSubjectName());
    }

    @Test
    @DisplayName("routes the student enrollment lookup using the studentId query parameter")
    void givenStudentId_whenListingStudentEnrollments_thenReturnsOk() throws Exception {
        when(enrollmentService.getEnrollmentsByStudent(7L)).thenReturn(List.of());

        mockMvc.perform(get("/enrollment/student/enrollments").param("studentId", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(enrollmentService).getEnrollmentsByStudent(7L);
    }

    @Test
    @DisplayName("routes the subject enrollment lookup using the subjectName query parameter")
    void givenSubjectName_whenListingSubjectEnrollments_thenReturnsOk() throws Exception {
        when(enrollmentService.getEnrollmentsBySubject("Algebra")).thenReturn(List.of());

        mockMvc.perform(get("/enrollment/subject/enrollments").param("subjectName", "Algebra"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(enrollmentService).getEnrollmentsBySubject("Algebra");
    }

    @Test
    @DisplayName("routes professor approval and returns HTTP 200")
    void givenEnrollmentId_whenApproving_thenReturnsStatusMessage() throws Exception {
        when(enrollmentService.approveEnrollment(12L)).thenReturn(new EnrollmentStatusMessageDto("Enrollment is approved"));

        mockMvc.perform(put("/enrollment/approve").param("enrollmentId", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Enrollment is approved"));

        verify(enrollmentService).approveEnrollment(12L);
    }

    @Test
    @DisplayName("routes professor rejection using the enrollmentId query parameter")
    void givenEnrollmentId_whenRejecting_thenReturnsStatusMessage() throws Exception {
        when(enrollmentService.rejectEnrollment(13L)).thenReturn(new EnrollmentStatusMessageDto("Enrollment is rejected"));

        mockMvc.perform(put("/enrollment/reject").param("enrollmentId", "13"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Enrollment is rejected"));

        verify(enrollmentService).rejectEnrollment(13L);
    }

    @Test
    @DisplayName("routes point updates with both required query parameters")
    void givenEnrollmentIdAndPoints_whenAddingPoints_thenReturnsUpdatedPoints() throws Exception {
        when(enrollmentService.addPoints(14L, 25)).thenReturn(new PointsMsgDto(7L, 25));

        mockMvc.perform(put("/enrollment/add/points")
                        .param("enrollmentId", "14")
                        .param("points", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(7))
                .andExpect(jsonPath("$.points").value(25));

        verify(enrollmentService).addPoints(14L, 25);
    }

    @Test
    @DisplayName("routes professor completion using the enrollmentId query parameter")
    void givenEnrollmentId_whenFinishing_thenReturnsStatusMessage() throws Exception {
        when(enrollmentService.finishEnrollment(15L)).thenReturn(new EnrollmentStatusMessageDto("Enrollment is completed"));

        mockMvc.perform(put("/enrollment/finish").param("enrollmentId", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Enrollment is completed"));

        verify(enrollmentService).finishEnrollment(15L);
    }

    @Test
    @DisplayName("routes the available subject listing and returns HTTP 200")
    void whenListingAvailableSubjects_thenReturnsSubjects() throws Exception {
        when(enrollmentService.getAvailableSubjectsToEnroll()).thenReturn(List.of(new SubjectInfoDto("Algebra", 40L)));

        mockMvc.perform(get("/subjects/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Algebra"))
                .andExpect(jsonPath("$[0].id").value(40));

        verify(enrollmentService).getAvailableSubjectsToEnroll();
    }
}