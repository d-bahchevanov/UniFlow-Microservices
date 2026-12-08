package com.uniflow.enrollservice.service.impl;

import com.uniflow.enrollservice.client.AcademyClient;
import com.uniflow.enrollservice.client.ProfileClient;
import com.uniflow.enrollservice.dto.EnrollmentStatusMessageDto;
import com.uniflow.enrollservice.dto.PointsMsgDto;
import com.uniflow.enrollservice.dto.client.SubjectInfoDto;
import com.uniflow.enrollservice.dto.EnrollmentRequestDto;
import com.uniflow.enrollservice.dto.EnrollmentResponseDto;
import com.uniflow.enrollservice.dto.client.StudentProfileResponseDto;
import com.uniflow.enrollservice.dto.client.ProfessorFacultyContextDto;
import com.uniflow.enrollservice.enums.EnrollmentStatus;
import com.uniflow.enrollservice.exception.domain.EnrollmentAlreadyExistsException;
import com.uniflow.enrollservice.exception.domain.EnrollmentNotFoundException;
import com.uniflow.enrollservice.exception.domain.InvalidEnrollmentStateException;
import com.uniflow.enrollservice.exception.domain.InvalidPointsException;
import com.uniflow.enrollservice.model.Enrollment;
import com.uniflow.enrollservice.repository.EnrollmentRepository;
import com.uniflow.enrollservice.service.EnrollmentService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.uniflow.enrollservice.enums.EnrollmentStatus.*;

@AllArgsConstructor
@Service
public class EnrollmentServiceImpl implements EnrollmentService {
    private final EnrollmentRepository enrollmentRepository;
    private final AcademyClient academyClient;
    private final ProfileClient profileClient;
    @Override
    public EnrollmentResponseDto enrollStudent(EnrollmentRequestDto enrollmentRequestDto) {
        SubjectInfoDto subject = getAvailableSubjectsToEnroll().stream()
                .filter(s -> s.getName().equals(enrollmentRequestDto.getSubjectName()))
                .findFirst()
                .orElseThrow(() -> new InvalidEnrollmentStateException("Subject is not available for enrollment"));
        StudentProfileResponseDto studentProfileResponseDto = profileClient.getStudentProfileInfo();
        String subjectName = subject.getName();
        long subjectId = academyClient.getSubjectIdByNameInternal(subjectName);
        Long studentId = studentProfileResponseDto.getStudentId();
        int yearOfStudy = studentProfileResponseDto.getYearOfStudy();
        if (enrollmentRepository.existsByStudentIdAndSubjectIdAndYear(studentId, subjectId, yearOfStudy)) {
            throw new EnrollmentAlreadyExistsException("This enrollment for this student already exists");
        }
            String facultyName = studentProfileResponseDto.getFacultyName();
            String specializationName = studentProfileResponseDto.getSpecializationName();
            Long facultyId = academyClient.getFacultyIdByNameInternal(facultyName);
            Long specializationId = academyClient.getSpecializationIdByNameInternal(specializationName);
            Enrollment enrollment = new Enrollment(studentId,
                    facultyId,
                    specializationId,
                    subjectId,
                    yearOfStudy,
                    PENDING);
            enrollmentRepository.save(enrollment);
            return new EnrollmentResponseDto(studentId,
                    facultyName,
                    specializationName,
                    subjectName,
                    yearOfStudy,
                    PENDING);
        }

    @Override
    @Transactional
    public EnrollmentStatusMessageDto approveEnrollment(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId).orElseThrow(() -> new EnrollmentNotFoundException("No such enrollment"));
        ensureProfessorOwnsEnrollment(enrollment);
        if (enrollment.getStatus() != PENDING) {
            throw new InvalidEnrollmentStateException("Enrollment is not pending");
        }
        enrollment.setStatus(EnrollmentStatus.APPROVED);
        String message = "Enrollment is " + enrollment.getStatus().toString().toLowerCase();;
        return new EnrollmentStatusMessageDto(message);
    }

    @Override
    @Transactional
    public EnrollmentStatusMessageDto rejectEnrollment(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId).orElseThrow(() -> new EnrollmentNotFoundException("No such enrollment"));
        ensureProfessorOwnsEnrollment(enrollment);
        if (enrollment.getStatus() != PENDING) {
            throw new InvalidEnrollmentStateException("Enrollment is not pending");
        }
        enrollment.setStatus(EnrollmentStatus.REJECTED);
        String message = "Enrollment is " + enrollment.getStatus().toString().toLowerCase();;
        return new EnrollmentStatusMessageDto(message);
    }

    @Override
    @Transactional
    public PointsMsgDto addPoints(Long enrollmentId, int points) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId).orElseThrow(() -> new EnrollmentNotFoundException("No such enrollment"));
        ensureProfessorOwnsEnrollment(enrollment);
        if (enrollment.getStatus() == REJECTED || enrollment.getStatus() == PENDING) {
            throw new InvalidEnrollmentStateException("Enrollment is not active");
        }
        if (points <= 0.0) {
            throw new InvalidPointsException("Points should be positive value");
        }
        int pointsAccumulated = enrollment.getPoints() + points;
        if (pointsAccumulated > 100) {
            throw new InvalidPointsException("Can not have more than 100 points");
        }
        enrollment.setPoints(pointsAccumulated);
        return new PointsMsgDto(enrollment.getStudentId(), enrollment.getPoints());
    }

    @Override
    @Transactional
    public EnrollmentStatusMessageDto finishEnrollment(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId).orElseThrow(() -> new EnrollmentNotFoundException("No such enrollment"));
        ensureProfessorOwnsEnrollment(enrollment);
        if (enrollment.getStatus() != APPROVED) {
            throw new InvalidEnrollmentStateException("Enrollment is not active");
        }
        int points = enrollment.getPoints();
        if (points >= 50) {
            enrollment.setStatus(EnrollmentStatus.COMPLETED);
        } else {
            enrollment.setStatus(EnrollmentStatus.FAILED);
        }
        String message = "Enrollment is " + enrollment.getStatus().toString().toLowerCase();
        return new EnrollmentStatusMessageDto(message);
    }

    @Override
    public List<EnrollmentResponseDto> getEnrollmentsByStudent(Long studentId) {
        return enrollmentRepository.findAllByStudentId(studentId).stream().map(e -> new EnrollmentResponseDto(
                e.getStudentId(),
                        academyClient.getFacultyNameByIdInternal(e.getFacultyId()),
                        academyClient.getSpecializationNameByIdInternal(e.getSpecializationId()),
                        academyClient.getSubjectNameByIdInternal(e.getSubjectId()),
                        e.getYear(),
                e.getStatus()
                )).filter(enrollmentResponseDto -> enrollmentResponseDto.getStatus() != PENDING &&
                        enrollmentResponseDto.getStatus() != REJECTED)
                .toList();
    }

    @Override
    public List<EnrollmentResponseDto> getEnrollmentsBySubject(String subjectName) {
        long subjectId = academyClient.getSubjectIdByNameInternal(subjectName);
        return enrollmentRepository.findAllBySubjectId(subjectId).stream().map(e -> new EnrollmentResponseDto(
                        e.getStudentId(),
                        academyClient.getFacultyNameByIdInternal(e.getFacultyId()),
                        academyClient.getSpecializationNameByIdInternal(e.getSpecializationId()),
                        academyClient.getSubjectNameByIdInternal(e.getSubjectId()),
                        e.getPoints(),
                        e.getStatus()
                ))
                .filter(enrollmentResponseDto -> enrollmentResponseDto.getStatus() != PENDING &&
                        enrollmentResponseDto.getStatus() != REJECTED)
                .toList();
    }

    @Override
    public List<SubjectInfoDto> getAvailableSubjectsToEnroll() {
        List<SubjectInfoDto> subjects = academyClient.getAvailableSubjects();
        return subjects.stream().toList();
    }

    private void ensureProfessorOwnsEnrollment(Enrollment enrollment) {
        ProfessorFacultyContextDto professorContext = profileClient.getProfessorFacultyContext();
        if (professorContext.getFacultyId() == null || professorContext.getFacultyId() != enrollment.getFacultyId()) {
            throw new AccessDeniedException("Professor may only manage enrollments within their faculty");
        }
    }
}
