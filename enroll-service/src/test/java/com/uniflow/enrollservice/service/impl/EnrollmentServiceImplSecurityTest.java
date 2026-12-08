package com.uniflow.enrollservice.service.impl;

import com.uniflow.enrollservice.EnrollmentTestData;
import com.uniflow.enrollservice.client.AcademyClient;
import com.uniflow.enrollservice.client.ProfileClient;
import com.uniflow.enrollservice.dto.EnrollmentRequestDto;
import com.uniflow.enrollservice.dto.EnrollmentResponseDto;
import com.uniflow.enrollservice.dto.client.ProfessorFacultyContextDto;
import com.uniflow.enrollservice.dto.client.StudentProfileResponseDto;
import com.uniflow.enrollservice.dto.client.SubjectInfoDto;
import com.uniflow.enrollservice.enums.EnrollmentStatus;
import com.uniflow.enrollservice.model.Enrollment;
import com.uniflow.enrollservice.repository.EnrollmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnrollmentServiceImplSecurityTest {
    private final EnrollmentRepository enrollmentRepository = mock(EnrollmentRepository.class);
    private final ProfileClient profileClient = mock(ProfileClient.class);
    private final AcademyClient academyClient = mock(AcademyClient.class);
    private final EnrollmentServiceImpl enrollmentService = new EnrollmentServiceImpl(
            enrollmentRepository, academyClient, profileClient);
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        enrollment = EnrollmentTestData.enrollment(1L, 10L, 20L, 30L, 2026, EnrollmentStatus.PENDING, 0);
        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));
        when(profileClient.getProfessorFacultyContext()).thenReturn(new ProfessorFacultyContextDto(99L));
    }

    @Test
    void blocksApprovalOutsideProfessorsFaculty() {
        assertThrows(AccessDeniedException.class, () -> enrollmentService.approveEnrollment(1L));
        assertEquals(EnrollmentStatus.PENDING, enrollment.getStatus());
    }

    @Test
    void blocksRejectionOutsideProfessorsFaculty() {
        assertThrows(AccessDeniedException.class, () -> enrollmentService.rejectEnrollment(1L));
        assertEquals(EnrollmentStatus.PENDING, enrollment.getStatus());
    }

    @Test
    void blocksPointsOutsideProfessorsFaculty() {
        enrollment.setStatus(EnrollmentStatus.APPROVED);

        assertThrows(AccessDeniedException.class, () -> enrollmentService.addPoints(1L, 10));
        assertEquals(0, enrollment.getPoints());
    }

    @Test
    void blocksCompletionOutsideProfessorsFaculty() {
        enrollment.setStatus(EnrollmentStatus.APPROVED);

        assertThrows(AccessDeniedException.class, () -> enrollmentService.finishEnrollment(1L));
        assertEquals(EnrollmentStatus.APPROVED, enrollment.getStatus());
    }

    @Test
    void derivesEnrollmentStudentIdFromAuthenticatedProfile() {
        when(academyClient.getAvailableSubjects()).thenReturn(List.of(new SubjectInfoDto("Mathematics", 30L)));
        when(profileClient.getStudentProfileInfo()).thenReturn(
                new StudentProfileResponseDto(7L, "Science", "General", null, 2026));
        when(academyClient.getSubjectIdByNameInternal("Mathematics")).thenReturn(30L);
        when(academyClient.getFacultyIdByNameInternal("Science")).thenReturn(10L);
        when(academyClient.getSpecializationIdByNameInternal("General")).thenReturn(20L);
        when(enrollmentRepository.existsByStudentIdAndSubjectIdAndYear(7L, 30L, 2026)).thenReturn(false);
        EnrollmentRequestDto request = EnrollmentTestData.enrollmentRequest("Mathematics");

        EnrollmentResponseDto response = enrollmentService.enrollStudent(request);

        var enrollmentCaptor = org.mockito.ArgumentCaptor.forClass(Enrollment.class);
        verify(enrollmentRepository).save(enrollmentCaptor.capture());
        assertEquals(7L, enrollmentCaptor.getValue().getStudentId());
        assertEquals(10L, enrollmentCaptor.getValue().getFacultyId());
        assertEquals(20L, enrollmentCaptor.getValue().getSpecializationId());
        assertEquals(30L, enrollmentCaptor.getValue().getSubjectId());
        assertEquals(2026, enrollmentCaptor.getValue().getYear());
        assertEquals(EnrollmentStatus.PENDING, enrollmentCaptor.getValue().getStatus());
        assertEquals(7L, response.getStudentId());
        assertEquals("Science", response.getFacultyName());
        assertEquals("General", response.getSpecializationName());
        assertEquals("Mathematics", response.getSubjectName());
        assertEquals(2026, response.getYear());
        assertEquals(EnrollmentStatus.PENDING, response.getStatus());
    }
}