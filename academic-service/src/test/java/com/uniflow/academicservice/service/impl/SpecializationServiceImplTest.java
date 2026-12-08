package com.uniflow.academicservice.service.impl;

import com.uniflow.academicservice.AcademicTestData;
import com.uniflow.academicservice.dto.FacultySpecializationValidationRequest;
import com.uniflow.academicservice.dto.SpecializationCreateDto;
import com.uniflow.academicservice.exception.domain.faculty.FacultyNotFoundException;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationExistsException;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationFacultyMismatchException;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationNotFoundException;
import com.uniflow.academicservice.model.Faculty;
import com.uniflow.academicservice.model.Specialization;
import com.uniflow.academicservice.model.Subject;
import com.uniflow.academicservice.repository.FacultyRepository;
import com.uniflow.academicservice.repository.SpecializationRepository;
import com.uniflow.academicservice.repository.SubjectRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Specialization service unit tests")
class SpecializationServiceImplTest {
    @Mock
    private SpecializationRepository specializationRepository;
    @Mock
    private FacultyRepository facultyRepository;
    @Mock
    private SubjectRepository subjectRepository;
    @InjectMocks
    private SpecializationServiceImpl specializationService;

    @Test
    void createsSpecializationUnderAnExistingFaculty() {
        SpecializationCreateDto request = AcademicTestData.specializationCreateRequest("Physics", "Science");
        Faculty faculty = AcademicTestData.faculty("Science");
        when(specializationRepository.existsSpecializationByName("Physics")).thenReturn(false);
        when(facultyRepository.getFacultyByName("Science")).thenReturn(Optional.of(faculty));

        var result = specializationService.createSpecialization(request);

        assertEquals("Physics", result.getName());
        assertEquals("Science", result.getFacultyName());
        assertTrue(result.getSubjectsList().isEmpty());
        ArgumentCaptor<Specialization> captor = ArgumentCaptor.forClass(Specialization.class);
        verify(specializationRepository).save(captor.capture());
        assertEquals("Physics", captor.getValue().getName());
        assertEquals(faculty, captor.getValue().getFaculty());
    }

    @Test
    void rejectsDuplicateSpecializationBeforeFacultyLookup() {
        when(specializationRepository.existsSpecializationByName("Physics")).thenReturn(true);

        assertThrows(SpecializationExistsException.class,
                () -> specializationService.createSpecialization(
                        AcademicTestData.specializationCreateRequest("Physics", "Science")));

        verify(facultyRepository, never()).getFacultyByName(any());
        verify(specializationRepository, never()).save(any(Specialization.class));
    }

    @Test
    void rejectsCreationWhenFacultyDoesNotExist() {
        when(specializationRepository.existsSpecializationByName("Physics")).thenReturn(false);
        when(facultyRepository.getFacultyByName("Missing")).thenReturn(Optional.empty());

        assertThrows(FacultyNotFoundException.class,
                () -> specializationService.createSpecialization(
                        AcademicTestData.specializationCreateRequest("Physics", "Missing")));

        verify(specializationRepository, never()).save(any(Specialization.class));
    }

    @Test
    void returnsAllSpecializationsWithSubjectNames() {
        Faculty science = AcademicTestData.faculty("Science");
        Specialization physics = AcademicTestData.specialization("Physics", science);
        Specialization chemistry = AcademicTestData.specialization("Chemistry", science);
        when(specializationRepository.findAll()).thenReturn(List.of(physics, chemistry));
        when(subjectRepository.findSubjectsBySpecialization_Name("Physics"))
                .thenReturn(List.of(AcademicTestData.subject("Mechanics", physics, 1)));
        when(subjectRepository.findSubjectsBySpecialization_Name("Chemistry")).thenReturn(List.of());

        var result = specializationService.getAllSpecializations();

        assertEquals(2, result.size());
        assertEquals("Science", result.getFirst().getFacultyName());
        assertEquals("Mechanics", result.getFirst().getSubjectsList().getFirst().getName());
        assertTrue(result.getLast().getSubjectsList().isEmpty());
    }

    @Test
    void returnsSpecializationsForFacultyWithSubjectNames() {
        Faculty science = AcademicTestData.faculty("Science");
        Specialization physics = AcademicTestData.specialization("Physics", science);
        when(specializationRepository.findSpecializationsByFaculty_Name("Science")).thenReturn(List.of(physics));
        when(subjectRepository.findSubjectsBySpecialization_Name("Physics"))
                .thenReturn(List.of(AcademicTestData.subject("Mechanics", physics, 1)));

        var result = specializationService.getSpecializationsByFaculty("Science");

        assertEquals(1, result.size());
        assertEquals("Physics", result.getFirst().getName());
        assertEquals("Mechanics", result.getFirst().getSubjectsList().getFirst().getName());
    }

    @Test
    void looksUpSpecializationByNameAndMapsSubjects() {
        Faculty science = AcademicTestData.faculty("Science");
        Specialization physics = AcademicTestData.specialization("Physics", science);
        when(specializationRepository.findByName("Physics")).thenReturn(Optional.of(physics));
        when(subjectRepository.findSubjectsBySpecialization_Name("Physics"))
                .thenReturn(List.of(AcademicTestData.subject("Mechanics", physics, 1)));

        var result = specializationService.getSpecializationByName("Physics");

        assertEquals("Physics", result.getName());
        assertEquals("Science", result.getFacultyName());
        assertEquals("Mechanics", result.getSubjectsList().getFirst().getName());
    }

    @Test
    void rejectsUnknownSpecializationName() {
        when(specializationRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SpecializationNotFoundException.class,
                () -> specializationService.getSpecializationByName("Missing"));

        verifyNoInteractions(subjectRepository);
    }

    @Test
    void delegatesNameExistenceCheck() {
        when(specializationRepository.existsSpecializationByName("Physics")).thenReturn(true);

        assertTrue(specializationService.specializationExistsByName("Physics"));
    }

    @Test
    void validatesSpecializationWhenFacultyMatches() {
        when(specializationRepository.findByName("Physics"))
                .thenReturn(Optional.of(new Specialization("Physics", new Faculty("Science"))));

        specializationService.validateSpecializationBelongsToFaculty("Physics", "Science");

        verify(specializationRepository).findByName("Physics");
    }

    @Test
    void rejectsSpecializationValidationWhenNameDoesNotExist() {
        when(specializationRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SpecializationNotFoundException.class,
                () -> specializationService.validateSpecializationBelongsToFaculty("Missing", "Science"));
    }

    @Test
    void rejectsSpecializationValidationForDifferentFaculty() {
        when(specializationRepository.findByName("Physics"))
                .thenReturn(Optional.of(new Specialization("Physics", new Faculty("Science"))));

        assertThrows(SpecializationFacultyMismatchException.class,
                () -> specializationService.validateSpecializationBelongsToFaculty("Physics", "Arts"));
    }

    @Test
    void deletesExistingSpecialization() {
        when(specializationRepository.existsSpecializationByName("Physics")).thenReturn(true);

        specializationService.deleteSpecialization("Physics");

        verify(specializationRepository).deleteSpecializationByName("Physics");
    }

    @Test
    void rejectsDeleteForMissingSpecialization() {
        when(specializationRepository.existsSpecializationByName("Missing")).thenReturn(false);

        assertThrows(SpecializationNotFoundException.class, () -> specializationService.deleteSpecialization("Missing"));

        verify(specializationRepository, never()).deleteSpecializationByName("Missing");
    }

    @Test
    void looksUpSpecializationByIdAndMapsSubjects() {
        Faculty science = AcademicTestData.faculty("Science");
        Specialization physics = AcademicTestData.specializationWithId(11L, "Physics", science);
        when(specializationRepository.existsById(11L)).thenReturn(true);
        when(specializationRepository.findById(11L)).thenReturn(Optional.of(physics));
        when(subjectRepository.findSubjectsBySpecialization_Name("Physics"))
                .thenReturn(List.of(AcademicTestData.subject("Mechanics", physics, 1)));

        var result = specializationService.getSpecializationById(11L);

        assertEquals("Physics", result.getName());
        assertEquals("Science", result.getFacultyName());
        assertEquals("Mechanics", result.getSubjectsList().getFirst().getName());
    }

    @Test
    void rejectsIdLookupWhenSpecializationDoesNotExist() {
        when(specializationRepository.existsById(404L)).thenReturn(false);

        assertThrows(SpecializationNotFoundException.class, () -> specializationService.getSpecializationById(404L));

        verify(specializationRepository, never()).findById(404L);
    }

    @Test
    void rejectsIdLookupIfSpecializationDisappearsAfterExistenceCheck() {
        when(specializationRepository.existsById(11L)).thenReturn(true);
        when(specializationRepository.findById(11L)).thenReturn(Optional.empty());

        assertThrows(SpecializationNotFoundException.class, () -> specializationService.getSpecializationById(11L));
    }

    @Test
    void validatesFacultySpecializationAssociation() {
        when(specializationRepository.existsSpecializationByIdAndFaculty_Id(11L, 7L)).thenReturn(true);

        specializationService.validateFacultySpecialization(new FacultySpecializationValidationRequest(7L, 11L));

        verify(specializationRepository).existsSpecializationByIdAndFaculty_Id(11L, 7L);
    }

    @Test
    void rejectsInvalidFacultySpecializationAssociation() {
        when(specializationRepository.existsSpecializationByIdAndFaculty_Id(11L, 7L)).thenReturn(false);

        assertThrows(SpecializationFacultyMismatchException.class,
                () -> specializationService.validateFacultySpecialization(new FacultySpecializationValidationRequest(7L, 11L)));
    }

    @Test
    void resolvesSpecializationNameById() {
        when(specializationRepository.existsById(11L)).thenReturn(true);
        when(specializationRepository.findById(11L))
                .thenReturn(Optional.of(AcademicTestData.specializationWithId(11L, "Physics",
                        AcademicTestData.faculty("Science"))));
        when(subjectRepository.findSubjectsBySpecialization_Name("Physics")).thenReturn(List.of());

        assertEquals("Physics", specializationService.getSpecializationNameById(11L));
    }

    @Test
    void resolvesSpecializationIdByName() {
        when(specializationRepository.findByName("Physics"))
                .thenReturn(Optional.of(AcademicTestData.specializationWithId(11L, "Physics",
                        AcademicTestData.faculty("Science"))));

        assertEquals(11L, specializationService.getSpecializationIdByName("Physics"));
    }

    @Test
    void rejectsSpecializationIdResolutionForUnknownName() {
        when(specializationRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SpecializationNotFoundException.class, () -> specializationService.getSpecializationIdByName("Missing"));
    }

}