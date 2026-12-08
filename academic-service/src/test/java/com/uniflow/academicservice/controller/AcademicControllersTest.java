package com.uniflow.academicservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniflow.academicservice.dto.DomainNameDto;
import com.uniflow.academicservice.dto.FacultyResponseDto;
import com.uniflow.academicservice.dto.SpecializationResponseDto;
import com.uniflow.academicservice.dto.SubjectResponseDto;
import com.uniflow.academicservice.dto.client.SubjectInfoDto;
import com.uniflow.academicservice.exception.domain.faculty.FacultyExistsException;
import com.uniflow.academicservice.exception.domain.faculty.FacultyNotFoundException;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationExistsException;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationFacultyMismatchException;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationNotFoundException;
import com.uniflow.academicservice.exception.domain.subject.SubjectExistsException;
import com.uniflow.academicservice.exception.domain.subject.SubjectNotFoundException;
import com.uniflow.academicservice.exception.domain.subject.SubjectSpecializationMismatchException;
import com.uniflow.academicservice.exception.handler.GlobalExceptionHandler;
import com.uniflow.academicservice.service.FacultyService;
import com.uniflow.academicservice.service.SpecializationService;
import com.uniflow.academicservice.service.SubjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Academic REST controller unit tests")
@ExtendWith(MockitoExtension.class)
class AcademicControllersTest {
    @Mock
    private FacultyService facultyService;
    @Mock
    private SpecializationService specializationService;
    @Mock
    private SubjectService subjectService;

    private MockMvc facultyMvc;
    private MockMvc specializationMvc;
    private MockMvc subjectMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();
        facultyMvc = MockMvcBuilders.standaloneSetup(new FacultyController(facultyService))
                .setControllerAdvice(exceptionHandler).build();
        specializationMvc = MockMvcBuilders.standaloneSetup(new SpecializationController(specializationService))
                .setControllerAdvice(exceptionHandler).build();
        subjectMvc = MockMvcBuilders.standaloneSetup(new SubjectController(subjectService))
                .setControllerAdvice(exceptionHandler).build();
    }

    @Test
    @DisplayName("faculty creation returns 201 and passes the request DTO to the service")
    void facultyCreateReturnsCreated() throws Exception {
        when(facultyService.createFaculty(any())).thenReturn("Science");

        facultyMvc.perform(post("/faculty/create")
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("facultyName", "Science"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$").value("Science"));

        verify(facultyService).createFaculty(org.mockito.ArgumentMatchers.argThat(request ->
                request.getFacultyName().equals("Science")));
    }

    @Test
    @DisplayName("faculty listing returns mapped service results with 200")
    void facultyListReturnsOk() throws Exception {
        when(facultyService.getAllFaculties()).thenReturn(List.of(
                new FacultyResponseDto("Science", List.of(new DomainNameDto("Physics")))));

        facultyMvc.perform(get("/faculty/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Science"))
                .andExpect(jsonPath("$[0].specializationList[0].name").value("Physics"));
    }

    @Test
    @DisplayName("faculty not-found exception maps to standardized 404 response")
    void facultyNotFoundMapsToNotFound() throws Exception {
        when(facultyService.getFacultyByName("Missing")).thenThrow(new FacultyNotFoundException("No such faculty exists"));

        facultyMvc.perform(get("/faculty/get/Missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No such faculty exists"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("faculty conflict exception maps to the handler's 400 response")
    void facultyConflictMapsToBadRequest() throws Exception {
        when(facultyService.createFaculty(any())).thenThrow(new FacultyExistsException("This faculty already exists"));

        facultyMvc.perform(post("/faculty/create")
                        .contentType(APPLICATION_JSON)
                        .content("{\"facultyName\":\"Science\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This faculty already exists"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("specialization creation returns 201 with its response DTO")
    void specializationCreateReturnsCreated() throws Exception {
        when(specializationService.createSpecialization(any()))
                .thenReturn(new SpecializationResponseDto("Physics", "Science", List.of()));

        specializationMvc.perform(post("/specialization/create")
                        .contentType(APPLICATION_JSON)
                        .content("{\"specializationName\":\"Physics\",\"facultyName\":\"Science\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Physics"))
                .andExpect(jsonPath("$.facultyName").value("Science"));

        verify(specializationService).createSpecialization(org.mockito.ArgumentMatchers.argThat(request ->
                request.getSpecializationName().equals("Physics") && request.getFacultyName().equals("Science")));
    }

    @Test
    @DisplayName("specialization conflict exception maps to the handler's 400 response")
    void specializationConflictMapsToBadRequest() throws Exception {
        when(specializationService.createSpecialization(any()))
                .thenThrow(new SpecializationExistsException("This specialization already exists"));

        specializationMvc.perform(post("/specialization/create")
                        .contentType(APPLICATION_JSON)
                        .content("{\"specializationName\":\"Physics\",\"facultyName\":\"Science\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This specialization already exists"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("specialization lookup returns its service response with 200")
    void specializationLookupReturnsOk() throws Exception {
        when(specializationService.getSpecializationByName("Physics"))
                .thenReturn(new SpecializationResponseDto("Physics", "Science", List.of(new DomainNameDto("Mechanics"))));

        specializationMvc.perform(get("/specialization/get/Physics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Physics"))
                .andExpect(jsonPath("$.subjectsList[0].name").value("Mechanics"));
    }

    @Test
    @DisplayName("specialization not-found exception maps to standardized 404 response")
    void specializationNotFoundMapsToNotFound() throws Exception {
        when(specializationService.getSpecializationByName("Missing"))
                .thenThrow(new SpecializationNotFoundException("No such specialization"));

        specializationMvc.perform(get("/specialization/get/Missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No such specialization"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("specialization faculty mismatch maps to the handler's 400 response")
    void specializationMismatchMapsToBadRequest() throws Exception {
        doThrow(new SpecializationFacultyMismatchException("Specialization does not belong to the given faculty"))
                .when(specializationService).validateSpecializationBelongsToFaculty("Physics", "Arts");

        specializationMvc.perform(post("/specialization/validate")
                        .param("specializationName", "Physics")
                        .param("facultyName", "Arts"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Specialization does not belong to the given faculty"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("subject creation returns 201 and serialized response fields")
    void subjectCreateReturnsCreated() throws Exception {
        when(subjectService.createSubject(any())).thenReturn(new SubjectResponseDto("Mechanics", "Physics", 1));

        subjectMvc.perform(post("/subject/create")
                        .contentType(APPLICATION_JSON)
                        .content("{\"specializationName\":\"Physics\",\"subjectName\":\"Mechanics\",\"year\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Mechanics"))
                .andExpect(jsonPath("$.specializationName").value("Physics"))
                .andExpect(jsonPath("$.year").value(1));

        verify(subjectService).createSubject(org.mockito.ArgumentMatchers.argThat(request ->
                request.getSubjectName().equals("Mechanics") && request.getSpecializationName().equals("Physics")
                        && request.getYear() == 1));
    }

    @Test
    @DisplayName("subject lookup returns the matching DTO with 200")
    void subjectLookupReturnsOk() throws Exception {
        when(subjectService.getSubjectByName("Mechanics")).thenReturn(new SubjectResponseDto("Mechanics", "Physics", 1));

        subjectMvc.perform(get("/subject/get/Mechanics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mechanics"))
                .andExpect(jsonPath("$.specializationName").value("Physics"))
                .andExpect(jsonPath("$.year").value(1));
    }

    @Test
    @DisplayName("subject not-found exception maps to standardized 404 response")
    void subjectNotFoundMapsToNotFound() throws Exception {
        when(subjectService.getSubjectByName("Missing")).thenThrow(new SubjectNotFoundException("No such subject"));

        subjectMvc.perform(get("/subject/get/Missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No such subject"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("subject conflict exception maps to the handler's 400 response")
    void subjectConflictMapsToBadRequest() throws Exception {
        when(subjectService.createSubject(any())).thenThrow(new SubjectExistsException("Subject already exists"));

        subjectMvc.perform(post("/subject/create")
                        .contentType(APPLICATION_JSON)
                        .content("{\"specializationName\":\"Physics\",\"subjectName\":\"Mechanics\",\"year\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Subject already exists"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("subject specialization mismatch maps to the handler's 400 response")
    void subjectMismatchMapsToBadRequest() throws Exception {
        doThrow(new SubjectSpecializationMismatchException("Subject does not belong to the given specialization"))
                .when(subjectService).validateSubjectBelongsToSpecialization("Mechanics", "Chemistry");

        subjectMvc.perform(post("/subject/validate")
                        .param("subjectName", "Mechanics")
                        .param("specializationName", "Chemistry"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Subject does not belong to the given specialization"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("available-subject route returns profile-mapped subjects with 200")
    void availableSubjectsReturnsOk() throws Exception {
        when(subjectService.getAvailableSubjectsToEnroll()).thenReturn(List.of(new SubjectInfoDto("Mechanics", 101L)));

        subjectMvc.perform(get("/subject/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Mechanics"))
                .andExpect(jsonPath("$[0].subjectId").value(101));
    }
}