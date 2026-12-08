package com.uniflow.enrollservice;

import com.uniflow.enrollservice.dto.EnrollmentRequestDto;
import com.uniflow.enrollservice.enums.EnrollmentStatus;
import com.uniflow.enrollservice.model.Enrollment;
import org.springframework.test.util.ReflectionTestUtils;

public final class EnrollmentTestData {
    private EnrollmentTestData() {
    }

    public static Enrollment enrollment(long studentId, long facultyId, long specializationId, long subjectId,
                                        int year, EnrollmentStatus status, int points) {
        Enrollment enrollment = new Enrollment(studentId, facultyId, specializationId, subjectId, year, status);
        enrollment.setPoints(points);
        return enrollment;
    }

    public static EnrollmentRequestDto enrollmentRequest(String subjectName) {
        EnrollmentRequestDto request = new EnrollmentRequestDto();
        ReflectionTestUtils.setField(request, "subjectName", subjectName);
        return request;
    }
}