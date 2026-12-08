package com.uniflow.academicservice.service.impl;

import com.uniflow.academicservice.AcademicTestData;
import com.uniflow.academicservice.dto.FacultyCreateDto;
import com.uniflow.academicservice.exception.domain.faculty.FacultyExistsException;
import com.uniflow.academicservice.exception.domain.faculty.FacultyNotFoundException;
import com.uniflow.academicservice.model.Faculty;
import com.uniflow.academicservice.model.Specialization;
import com.uniflow.academicservice.repository.FacultyRepository;
import com.uniflow.academicservice.repository.SpecializationRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Faculty service unit tests")
class FacultyServiceImplTest {
    @Mock
    private FacultyRepository facultyRepository;
    @Mock
    private SpecializationRepository specializationRepository;
    @InjectMocks
    private FacultyServiceImpl facultyService;

    @Test
    void createsAndPersistsFacultyWhenItsNameIsAvailable() {
        FacultyCreateDto request = AcademicTestData.facultyCreateRequest("Science");
        when(facultyRepository.existsFacultyByName("Science")).thenReturn(false);

        String createdName = facultyService.createFaculty(request);

        assertEquals("Science", createdName);
        ArgumentCaptor<Faculty> facultyCaptor = ArgumentCaptor.forClass(Faculty.class);
        verify(facultyRepository).save(facultyCaptor.capture());
        assertEquals("Science", facultyCaptor.getValue().getName());
    }

    @Test
    void rejectsDuplicateFacultyWithoutSaving() {
        FacultyCreateDto request = AcademicTestData.facultyCreateRequest("Science");
        when(facultyRepository.existsFacultyByName("Science")).thenReturn(true);

        assertThrows(FacultyExistsException.class, () -> facultyService.createFaculty(request));

        verify(facultyRepository, never()).save(org.mockito.ArgumentMatchers.any(Faculty.class));
        verifyNoInteractions(specializationRepository);
    }

    @Test
    void returnsEveryFacultyWithItsSpecializationNames() {
        Faculty science = AcademicTestData.faculty("Science");
        Faculty arts = AcademicTestData.faculty("Arts");
        when(facultyRepository.findAll()).thenReturn(List.of(science, arts));
        when(specializationRepository.findSpecializationsByFaculty_Name("Science"))
                .thenReturn(List.of(AcademicTestData.specialization("Physics", science),
                        AcademicTestData.specialization("Chemistry", science)));
        when(specializationRepository.findSpecializationsByFaculty_Name("Arts")).thenReturn(List.of());

        var result = facultyService.getAllFaculties();

        assertEquals(2, result.size());
        assertEquals("Science", result.get(0).getName());
        assertEquals(List.of("Physics", "Chemistry"),
                result.get(0).getSpecializationList().stream().map(item -> item.getName()).toList());
        assertEquals(List.of(), result.get(1).getSpecializationList());
    }

    @Test
    void looksUpFacultyByNameAndIncludesItsSpecializations() {
        Faculty science = AcademicTestData.faculty("Science");
        when(facultyRepository.getFacultyByName("Science")).thenReturn(Optional.of(science));
        when(specializationRepository.findSpecializationsByFaculty_Name("Science"))
                .thenReturn(List.of(AcademicTestData.specialization("Physics", science)));

        var result = facultyService.getFacultyByName("Science");

        assertEquals("Science", result.getName());
        assertEquals("Physics", result.getSpecializationList().getFirst().getName());
    }

    @Test
    void throwsWhenFacultyNameLookupFindsNoFaculty() {
        when(facultyRepository.getFacultyByName("Missing")).thenReturn(Optional.empty());

        assertThrows(FacultyNotFoundException.class, () -> facultyService.getFacultyByName("Missing"));

        verifyNoInteractions(specializationRepository);
    }

    @Test
    void deletesAnExistingFaculty() {
        when(facultyRepository.existsFacultyByName("Science")).thenReturn(true);

        facultyService.deleteFaculty("Science");

        verify(facultyRepository).deleteFacultyByName("Science");
    }

    @Test
    void rejectsDeleteWhenFacultyDoesNotExist() {
        when(facultyRepository.existsFacultyByName("Missing")).thenReturn(false);

        assertThrows(FacultyNotFoundException.class, () -> facultyService.deleteFaculty("Missing"));

        verify(facultyRepository, never()).deleteFacultyByName("Missing");
    }

    @Test
    void looksUpFacultyByIdAndIncludesItsSpecializations() {
        Faculty science = AcademicTestData.facultyWithId(7L, "Science");
        when(facultyRepository.getFacultyById(7L)).thenReturn(Optional.of(science));
        when(specializationRepository.findSpecializationsByFaculty_Name("Science"))
                .thenReturn(List.of(AcademicTestData.specialization("Physics", science)));

        var result = facultyService.getFacultyById(7L);

        assertEquals("Science", result.getName());
        assertEquals("Physics", result.getSpecializationList().getFirst().getName());
    }

    @Test
    void rejectsFacultyIdLookupWhenNoFacultyExists() {
        when(facultyRepository.getFacultyById(404L)).thenReturn(Optional.empty());

        assertThrows(FacultyNotFoundException.class, () -> facultyService.getFacultyById(404L));
    }

    @Test
    void validatesExistingFacultyId() {
        when(facultyRepository.findById(7L)).thenReturn(Optional.of(AcademicTestData.facultyWithId(7L, "Science")));

        facultyService.validateFaculty(7L);

        verify(facultyRepository).findById(7L);
    }

    @Test
    void rejectsMissingFacultyIdDuringValidation() {
        when(facultyRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(FacultyNotFoundException.class, () -> facultyService.validateFaculty(404L));
    }

    @Test
    void resolvesFacultyNameByIdThroughTheFacultyResponseLookup() {
        when(facultyRepository.getFacultyById(7L)).thenReturn(Optional.of(AcademicTestData.facultyWithId(7L, "Science")));
        when(specializationRepository.findSpecializationsByFaculty_Name("Science")).thenReturn(List.of());

        assertEquals("Science", facultyService.getFacultyNameById(7L));
    }

    @Test
    void resolvesFacultyIdByName() {
        when(facultyRepository.getFacultyByName("Science"))
                .thenReturn(Optional.of(AcademicTestData.facultyWithId(7L, "Science")));

        assertEquals(7L, facultyService.getFacultyIdByName("Science"));
    }

    @Test
    void rejectsFacultyIdResolutionForUnknownName() {
        when(facultyRepository.getFacultyByName("Missing")).thenReturn(Optional.empty());

        assertThrows(FacultyNotFoundException.class, () -> facultyService.getFacultyIdByName("Missing"));
    }
}