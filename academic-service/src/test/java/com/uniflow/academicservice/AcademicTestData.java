package com.uniflow.academicservice;

import com.uniflow.academicservice.dto.FacultyCreateDto;
import com.uniflow.academicservice.dto.SpecializationCreateDto;
import com.uniflow.academicservice.model.Faculty;
import com.uniflow.academicservice.model.Specialization;
import com.uniflow.academicservice.model.Subject;
import org.springframework.test.util.ReflectionTestUtils;

public final class AcademicTestData {
    private AcademicTestData() {
    }

    public static FacultyCreateDto facultyCreateRequest(String name) {
        FacultyCreateDto request = new FacultyCreateDto();
        ReflectionTestUtils.setField(request, "facultyName", name);
        return request;
    }

    public static SpecializationCreateDto specializationCreateRequest(String name, String facultyName) {
        SpecializationCreateDto request = new SpecializationCreateDto();
        ReflectionTestUtils.setField(request, "specializationName", name);
        ReflectionTestUtils.setField(request, "facultyName", facultyName);
        return request;
    }

    public static Faculty faculty(String name) {
        return new Faculty(name);
    }

    public static Faculty facultyWithId(long id, String name) {
        Faculty faculty = faculty(name);
        ReflectionTestUtils.setField(faculty, "id", id);
        return faculty;
    }

    public static Specialization specialization(String name, Faculty faculty) {
        return new Specialization(name, faculty);
    }

    public static Specialization specializationWithId(long id, String name, Faculty faculty) {
        Specialization specialization = specialization(name, faculty);
        ReflectionTestUtils.setField(specialization, "id", id);
        return specialization;
    }

    public static Subject subject(String name, Specialization specialization, int year) {
        return new Subject(name, specialization, year);
    }

    public static Subject subjectWithId(long id, String name, Specialization specialization, int year) {
        Subject subject = subject(name, specialization, year);
        ReflectionTestUtils.setField(subject, "id", id);
        return subject;
    }
}