package com.uniflow.enrollservice.service.impl;

import com.uniflow.enrollservice.EnrollmentTestData;
import com.uniflow.enrollservice.client.AcademyClient;
import com.uniflow.enrollservice.client.ProfileClient;
import com.uniflow.enrollservice.dto.EnrollmentRequestDto;
import com.uniflow.enrollservice.dto.client.ProfessorFacultyContextDto;
import com.uniflow.enrollservice.dto.client.StudentProfileResponseDto;
import com.uniflow.enrollservice.dto.client.SubjectInfoDto;
import com.uniflow.enrollservice.enums.EnrollmentStatus;
import com.uniflow.enrollservice.exception.domain.EnrollmentAlreadyExistsException;
import com.uniflow.enrollservice.exception.domain.EnrollmentNotFoundException;
import com.uniflow.enrollservice.exception.domain.InvalidEnrollmentStateException;
import com.uniflow.enrollservice.exception.domain.InvalidPointsException;
import com.uniflow.enrollservice.model.Enrollment;
import com.uniflow.enrollservice.repository.EnrollmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Enrollment service business logic")
class EnrollmentServiceImplTest {
    private static final long ENROLLMENT_ID = 10L;
    private static final long FACULTY_ID = 20L;
    private static final long SPECIALIZATION_ID = 30L;
    private static final long SUBJECT_ID = 40L;
    private static final long STUDENT_ID = 50L;

    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private AcademyClient academyClient;
    @Mock
    private ProfileClient profileClient;
    @InjectMocks
    private EnrollmentServiceImpl enrollmentService;

    @Test
    @DisplayName("rejects enrollment when the student already has the subject for their study year")
    void givenExistingStudentSubjectYear_whenEnrolling_thenRejectsWithoutPersisting() {
        when(academyClient.getAvailableSubjects()).thenReturn(List.of(new SubjectInfoDto("Mathematics", SUBJECT_ID)));
        when(profileClient.getStudentProfileInfo()).thenReturn(studentProfile());
        when(academyClient.getSubjectIdByNameInternal("Mathematics")).thenReturn(SUBJECT_ID);
        when(enrollmentRepository.existsByStudentIdAndSubjectIdAndYear(STUDENT_ID, SUBJECT_ID, 3)).thenReturn(true);

        assertThrows(EnrollmentAlreadyExistsException.class,
                () -> enrollmentService.enrollStudent(enrollmentRequest("Mathematics")));

        verify(enrollmentRepository, never()).save(any(Enrollment.class));
        verify(academyClient, never()).getFacultyIdByNameInternal("Science");
    }

    @Test
    @DisplayName("rejects a subject that is not in the currently available enrollment list")
    void givenUnavailableSubject_whenEnrolling_thenRejectsBeforeResolvingStudent() {
        when(academyClient.getAvailableSubjects()).thenReturn(List.of(new SubjectInfoDto("Physics", SUBJECT_ID)));

        assertThrows(InvalidEnrollmentStateException.class,
                () -> enrollmentService.enrollStudent(enrollmentRequest("Mathematics")));

        verifyNoInteractions(profileClient, enrollmentRepository);
    }

    @Test
    @DisplayName("propagates profile-service failures without resolving subject identifiers or saving")
    void givenProfileServiceFailure_whenEnrolling_thenPropagatesFailure() {
        IllegalStateException upstreamFailure = new IllegalStateException("profile service unavailable");
        when(academyClient.getAvailableSubjects()).thenReturn(List.of(new SubjectInfoDto("Mathematics", SUBJECT_ID)));
        when(profileClient.getStudentProfileInfo()).thenThrow(upstreamFailure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> enrollmentService.enrollStudent(enrollmentRequest("Mathematics")));

        assertSame(upstreamFailure, thrown);
        verify(academyClient, never()).getSubjectIdByNameInternal("Mathematics");
        verify(enrollmentRepository, never()).save(any(Enrollment.class));
    }

    @ParameterizedTest
    @CsvSource({"approve, APPROVED, approved", "reject, REJECTED, rejected"})
    @DisplayName("approves or rejects an owned pending enrollment")
    void givenOwnedPendingEnrollment_whenDecisionMade_thenChangesStatus(String decision,
                                                                         EnrollmentStatus expectedStatus,
                                                                         String expectedMessage) {
        Enrollment enrollment = ownedEnrollment(EnrollmentStatus.PENDING);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        var result = decision.equals("approve")
                ? enrollmentService.approveEnrollment(ENROLLMENT_ID)
                : enrollmentService.rejectEnrollment(ENROLLMENT_ID);

        assertEquals(expectedStatus, enrollment.getStatus());
        assertEquals("Enrollment is " + expectedMessage, result.getMessage());
    }

    @ParameterizedTest
    @CsvSource({"approve, APPROVED", "reject, REJECTED"})
    @DisplayName("does not allow a decision to transition an enrollment that is no longer pending")
    void givenNonPendingEnrollment_whenDecisionMade_thenRejectsTransition(String decision,
                                                                           EnrollmentStatus currentStatus) {
        Enrollment enrollment = ownedEnrollment(currentStatus);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        assertThrows(InvalidEnrollmentStateException.class, () -> {
            if (decision.equals("approve")) {
                enrollmentService.approveEnrollment(ENROLLMENT_ID);
            } else {
                enrollmentService.rejectEnrollment(ENROLLMENT_ID);
            }
        });

        assertEquals(currentStatus, enrollment.getStatus());
    }

    @Test
    @DisplayName("reports a missing enrollment before requesting professor context")
    void givenUnknownEnrollment_whenApproving_thenThrowsNotFound() {
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.empty());

        assertThrows(EnrollmentNotFoundException.class, () -> enrollmentService.approveEnrollment(ENROLLMENT_ID));

        verifyNoInteractions(profileClient);
    }

    @Test
    @DisplayName("denies a professor whose profile has no faculty assignment")
    void givenProfessorWithoutFaculty_whenApproving_thenDeniesMutation() {
        Enrollment enrollment = new Enrollment(STUDENT_ID, FACULTY_ID, SPECIALIZATION_ID, SUBJECT_ID, 3,
                EnrollmentStatus.PENDING);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));
        when(profileClient.getProfessorFacultyContext()).thenReturn(new ProfessorFacultyContextDto(null));

        assertThrows(AccessDeniedException.class, () -> enrollmentService.approveEnrollment(ENROLLMENT_ID));

        assertEquals(EnrollmentStatus.PENDING, enrollment.getStatus());
    }

    @Test
    @DisplayName("adds points to an approved enrollment up to the 100-point maximum")
    void givenApprovedEnrollmentAtNinetyPoints_whenAddingTen_thenReturnsOneHundred() {
        Enrollment enrollment = ownedEnrollment(EnrollmentStatus.APPROVED);
        enrollment.setPoints(90);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        var result = enrollmentService.addPoints(ENROLLMENT_ID, 10);

        assertEquals(STUDENT_ID, result.getStudentId());
        assertEquals(100, result.getPoints());
        assertEquals(100, enrollment.getPoints());
    }

    @Test
    @DisplayName("rejects a points total above 100 without changing the existing score")
    void givenApprovedEnrollment_whenAddedPointsExceedMaximum_thenRejectsWithoutMutation() {
        Enrollment enrollment = ownedEnrollment(EnrollmentStatus.APPROVED);
        enrollment.setPoints(90);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        assertThrows(InvalidPointsException.class, () -> enrollmentService.addPoints(ENROLLMENT_ID, 11));

        assertEquals(90, enrollment.getPoints());
    }

    @ParameterizedTest
    @CsvSource({"-1", "0"})
    @DisplayName("rejects negative or zero points from a professor without changing the score")
    void givenOwnedApprovedEnrollment_whenAddingNonPositivePoints_thenRejectsWithoutMutation(int points) {
        Enrollment enrollment = ownedEnrollment(EnrollmentStatus.APPROVED);
        enrollment.setPoints(25);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        assertThrows(InvalidPointsException.class, () -> enrollmentService.addPoints(ENROLLMENT_ID, points));

        assertEquals(25, enrollment.getPoints());
    }

    @ParameterizedTest
    @CsvSource({"PENDING", "REJECTED"})
    @DisplayName("does not add points to pending or rejected enrollments")
    void givenInactiveEnrollment_whenAddingPoints_thenRejectsTransition(EnrollmentStatus status) {
        Enrollment enrollment = ownedEnrollment(status);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        assertThrows(InvalidEnrollmentStateException.class, () -> enrollmentService.addPoints(ENROLLMENT_ID, 5));

        assertEquals(0, enrollment.getPoints());
    }

    @ParameterizedTest
    @CsvSource({"49, FAILED, failed", "50, COMPLETED, completed", "100, COMPLETED, completed"})
    @DisplayName("finishes an approved enrollment as failed below 50 and completed from 50 through 100")
    void givenApprovedEnrollment_whenFinishing_thenUsesPassingThreshold(int points,
                                                                         EnrollmentStatus expectedStatus,
                                                                         String expectedMessage) {
        Enrollment enrollment = ownedEnrollment(EnrollmentStatus.APPROVED);
        enrollment.setPoints(points);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        var result = enrollmentService.finishEnrollment(ENROLLMENT_ID);

        assertEquals(expectedStatus, enrollment.getStatus());
        assertEquals("Enrollment is " + expectedMessage, result.getMessage());
    }

    @Test
    @DisplayName("does not finish an enrollment until it has been approved")
    void givenPendingEnrollment_whenFinishing_thenRejectsTransition() {
        Enrollment enrollment = ownedEnrollment(EnrollmentStatus.PENDING);
        when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));

        assertThrows(InvalidEnrollmentStateException.class, () -> enrollmentService.finishEnrollment(ENROLLMENT_ID));

        assertEquals(EnrollmentStatus.PENDING, enrollment.getStatus());
    }

    @Test
    @DisplayName("maps enrollment names and returns only active or completed student records")
    void givenMixedStudentEnrollments_whenLookingUp_thenMapsAndFiltersPendingAndRejected() {
        Enrollment pending = enrollment(EnrollmentStatus.PENDING, 0);
        Enrollment rejected = enrollment(EnrollmentStatus.REJECTED, 0);
        Enrollment approved = enrollment(EnrollmentStatus.APPROVED, 25);
        when(enrollmentRepository.findAllByStudentId(STUDENT_ID)).thenReturn(List.of(pending, rejected, approved));
        when(academyClient.getFacultyNameByIdInternal(FACULTY_ID)).thenReturn("Science");
        when(academyClient.getSpecializationNameByIdInternal(SPECIALIZATION_ID)).thenReturn("Mathematics");
        when(academyClient.getSubjectNameByIdInternal(SUBJECT_ID)).thenReturn("Algebra");

        var results = enrollmentService.getEnrollmentsByStudent(STUDENT_ID);

        assertEquals(1, results.size());
        assertEquals(STUDENT_ID, results.getFirst().getStudentId());
        assertEquals("Science", results.getFirst().getFacultyName());
        assertEquals("Mathematics", results.getFirst().getSpecializationName());
        assertEquals("Algebra", results.getFirst().getSubjectName());
        assertEquals(3, results.getFirst().getYear());
        assertEquals(EnrollmentStatus.APPROVED, results.getFirst().getStatus());
    }

    @Test
    @DisplayName("resolves a subject name and filters pending and rejected subject enrollments")
    void givenMixedSubjectEnrollments_whenLookingUp_thenResolvesSubjectAndReturnsActiveRecords() {
        Enrollment pending = enrollment(EnrollmentStatus.PENDING, 0);
        Enrollment completed = enrollment(EnrollmentStatus.COMPLETED, 76);
        when(academyClient.getSubjectIdByNameInternal("Algebra")).thenReturn(SUBJECT_ID);
        when(enrollmentRepository.findAllBySubjectId(SUBJECT_ID)).thenReturn(List.of(pending, completed));
        when(academyClient.getFacultyNameByIdInternal(FACULTY_ID)).thenReturn("Science");
        when(academyClient.getSpecializationNameByIdInternal(SPECIALIZATION_ID)).thenReturn("Mathematics");
        when(academyClient.getSubjectNameByIdInternal(SUBJECT_ID)).thenReturn("Algebra");

        var results = enrollmentService.getEnrollmentsBySubject("Algebra");

        verify(academyClient).getSubjectIdByNameInternal("Algebra");
        assertEquals(1, results.size());
        assertEquals(76, results.getFirst().getYear());
        assertEquals(EnrollmentStatus.COMPLETED, results.getFirst().getStatus());
    }

    @Test
    @DisplayName("returns the available subjects provided by the academic service")
    void givenAvailableSubjects_whenListing_thenReturnsAcademicClientResult() {
        List<SubjectInfoDto> subjects = List.of(new SubjectInfoDto("Algebra", SUBJECT_ID));
        when(academyClient.getAvailableSubjects()).thenReturn(subjects);

        assertEquals(subjects, enrollmentService.getAvailableSubjectsToEnroll());
    }

    private Enrollment ownedEnrollment(EnrollmentStatus status) {
        when(profileClient.getProfessorFacultyContext()).thenReturn(new ProfessorFacultyContextDto(FACULTY_ID));
        return enrollment(status, 0);
    }

    private Enrollment enrollment(EnrollmentStatus status, int points) {
        return EnrollmentTestData.enrollment(STUDENT_ID, FACULTY_ID, SPECIALIZATION_ID, SUBJECT_ID, 3, status, points);
    }

    private StudentProfileResponseDto studentProfile() {
        return new StudentProfileResponseDto(STUDENT_ID, "Science", "Mathematics", null, 3);
    }

    private EnrollmentRequestDto enrollmentRequest(String subjectName) {
        return EnrollmentTestData.enrollmentRequest(subjectName);
    }
}