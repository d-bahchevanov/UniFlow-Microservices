package com.uniflow.academicservice.service.impl;

import com.uniflow.academicservice.AcademicTestData;
import com.uniflow.academicservice.client.ProfileClient;
import com.uniflow.academicservice.dto.SubjectCreateDto;
import com.uniflow.academicservice.dto.client.StudentAcademicInfoDto;
import com.uniflow.academicservice.dto.client.SubjectInfoDto;
import com.uniflow.academicservice.exception.domain.specialization.SpecializationNotFoundException;
import com.uniflow.academicservice.exception.domain.subject.SubjectExistsException;
import com.uniflow.academicservice.exception.domain.subject.SubjectNotFoundException;
import com.uniflow.academicservice.exception.domain.subject.SubjectSpecializationMismatchException;
import com.uniflow.academicservice.model.Specialization;
import com.uniflow.academicservice.model.Subject;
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
@DisplayName("Subject service unit tests")
class SubjectServiceImplTest {
    @Mock
    private SubjectRepository subjectRepository;
    @Mock
    private SpecializationRepository specializationRepository;
    @Mock
    private ProfileClient profileClient;
    @InjectMocks
    private SubjectServiceImpl subjectService;

    @Test
    void createsSubjectInExistingSpecialization() {
        SubjectCreateDto request = new SubjectCreateDto("Physics", "Mechanics", 1);
        Specialization specialization = AcademicTestData.specialization("Physics", AcademicTestData.faculty("Science"));
        when(subjectRepository.existsSubjectByName("Mechanics")).thenReturn(false);
        when(specializationRepository.findByName("Physics")).thenReturn(Optional.of(specialization));

        var result = subjectService.createSubject(request);

        assertEquals("Mechanics", result.getName());
        assertEquals("Physics", result.getSpecializationName());
        assertEquals(1, result.getYear());
        ArgumentCaptor<Subject> captor = ArgumentCaptor.forClass(Subject.class);
        verify(subjectRepository).save(captor.capture());
        assertEquals("Mechanics", captor.getValue().getName());
        assertEquals(specialization, captor.getValue().getSpecialization());
        assertEquals(1, captor.getValue().getYear());
    }

    @Test
    void rejectsDuplicateSubjectBeforeSpecializationLookup() {
        when(subjectRepository.existsSubjectByName("Mechanics")).thenReturn(true);

        assertThrows(SubjectExistsException.class,
                () -> subjectService.createSubject(new SubjectCreateDto("Physics", "Mechanics", 1)));

        verify(specializationRepository, never()).findByName(any());
        verify(subjectRepository, never()).save(any(Subject.class));
    }

    @Test
    void rejectsSubjectCreationWhenSpecializationDoesNotExist() {
        when(subjectRepository.existsSubjectByName("Mechanics")).thenReturn(false);
        when(specializationRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SpecializationNotFoundException.class,
                () -> subjectService.createSubject(new SubjectCreateDto("Missing", "Mechanics", 1)));

        verify(subjectRepository, never()).save(any(Subject.class));
    }

    @Test
    void returnsSubjectsForSpecializationWithTheirYears() {
        Specialization physics = AcademicTestData.specialization("Physics", AcademicTestData.faculty("Science"));
        when(subjectRepository.findSubjectsBySpecialization_Name("Physics"))
                .thenReturn(List.of(AcademicTestData.subject("Mechanics", physics, 1),
                        AcademicTestData.subject("Optics", physics, 2)));

        var result = subjectService.getSubjectsBySpecialization("Physics");

        assertEquals(2, result.size());
        assertEquals("Mechanics", result.getFirst().getName());
        assertEquals("Physics", result.getFirst().getSpecializationName());
        assertEquals(1, result.getFirst().getYear());
        assertEquals(2, result.getLast().getYear());
    }

    @Test
    void looksUpSubjectByNameAndMapsItsSpecializationAndYear() {
        Specialization physics = AcademicTestData.specialization("Physics", AcademicTestData.faculty("Science"));
        Subject subject = AcademicTestData.subject("Mechanics", physics, 1);
        when(subjectRepository.findByName("Mechanics")).thenReturn(Optional.of(subject));

        var result = subjectService.getSubjectByName("Mechanics");

        assertEquals("Mechanics", result.getName());
        assertEquals("Physics", result.getSpecializationName());
        assertEquals(1, result.getYear());
    }

    @Test
    void rejectsUnknownSubjectName() {
        when(subjectRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SubjectNotFoundException.class, () -> subjectService.getSubjectByName("Missing"));
    }

    @Test
    void returnsAllSubjects() {
        Specialization physics = AcademicTestData.specialization("Physics", AcademicTestData.faculty("Science"));
        Specialization chemistry = AcademicTestData.specialization("Chemistry", AcademicTestData.faculty("Science"));
        when(subjectRepository.findAll()).thenReturn(List.of(
                AcademicTestData.subject("Mechanics", physics, 1),
                AcademicTestData.subject("Organic Chemistry", chemistry, 2)));

        var result = subjectService.getAllSubjects();

        assertEquals(2, result.size());
        assertEquals("Physics", result.getFirst().getSpecializationName());
        assertEquals("Organic Chemistry", result.getLast().getName());
        assertEquals(2, result.getLast().getYear());
    }

    @Test
    void validatesSubjectBelongsToRequestedSpecialization() {
        when(subjectRepository.findByName("Mechanics"))
                .thenReturn(Optional.of(AcademicTestData.subject("Mechanics",
                        AcademicTestData.specialization("Physics", AcademicTestData.faculty("Science")), 1)));

        subjectService.validateSubjectBelongsToSpecialization("Mechanics", "Physics");

        verify(subjectRepository).findByName("Mechanics");
    }

    @Test
    void rejectsValidationForUnknownSubject() {
        when(subjectRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SubjectNotFoundException.class,
                () -> subjectService.validateSubjectBelongsToSpecialization("Missing", "Physics"));
    }

    @Test
    void rejectsSubjectBelongingToDifferentSpecialization() {
        when(subjectRepository.findByName("Mechanics"))
                .thenReturn(Optional.of(AcademicTestData.subject("Mechanics",
                        AcademicTestData.specialization("Physics", AcademicTestData.faculty("Science")), 1)));

        assertThrows(SubjectSpecializationMismatchException.class,
                () -> subjectService.validateSubjectBelongsToSpecialization("Mechanics", "Chemistry"));
    }

    @Test
    void delegatesSubjectExistenceCheck() {
        when(subjectRepository.existsSubjectByName("Mechanics")).thenReturn(false);

        assertFalse(subjectService.subjectExistsByName("Mechanics"));
    }

    @Test
    void deletesExistingSubject() {
        when(subjectRepository.existsSubjectByName("Mechanics")).thenReturn(true);

        subjectService.deleteSubject("Mechanics");

        verify(subjectRepository).deleteSubjectByName("Mechanics");
    }

    @Test
    void rejectsDeleteForMissingSubject() {
        when(subjectRepository.existsSubjectByName("Missing")).thenReturn(false);

        assertThrows(SubjectNotFoundException.class, () -> subjectService.deleteSubject("Missing"));

        verify(subjectRepository, never()).deleteSubjectByName("Missing");
    }

    @Test
    void getsAvailableSubjectsUsingProfileSpecializationAndStudyYear() {
        StudentAcademicInfoDto academicInfo = new StudentAcademicInfoDto("Physics", 2);
        Specialization physics = AcademicTestData.specializationWithId(11L, "Physics",
                AcademicTestData.faculty("Science"));
        when(profileClient.getStudentAcademicInfo()).thenReturn(academicInfo);
        when(specializationRepository.findByName("Physics")).thenReturn(Optional.of(physics));
        when(subjectRepository.getSubjectBySpecialization_IdAndYear(11L, 2))
                .thenReturn(List.of(AcademicTestData.subjectWithId(101L, "Optics", physics, 2)));

        List<SubjectInfoDto> result = subjectService.getAvailableSubjectsToEnroll();

        assertEquals(1, result.size());
        assertEquals("Optics", result.getFirst().getName());
        assertEquals(101L, result.getFirst().getSubjectId());
        verify(profileClient).getStudentAcademicInfo();
        verify(subjectRepository).getSubjectBySpecialization_IdAndYear(11L, 2);
    }

    @Test
    void returnsEmptyAvailableSubjectsWhenNoSubjectsMatchProfile() {
        when(profileClient.getStudentAcademicInfo()).thenReturn(new StudentAcademicInfoDto("Physics", 4));
        when(specializationRepository.findByName("Physics")).thenReturn(Optional.of(
                AcademicTestData.specializationWithId(11L, "Physics", AcademicTestData.faculty("Science"))));
        when(subjectRepository.getSubjectBySpecialization_IdAndYear(11L, 4)).thenReturn(List.of());

        assertTrue(subjectService.getAvailableSubjectsToEnroll().isEmpty());
    }

    @Test
    void rejectsAvailableSubjectLookupWhenProfileSpecializationIsUnknown() {
        when(profileClient.getStudentAcademicInfo()).thenReturn(new StudentAcademicInfoDto("Missing", 2));
        when(specializationRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SpecializationNotFoundException.class, subjectService::getAvailableSubjectsToEnroll);

        verifyNoInteractions(subjectRepository);
    }

    @Test
    void propagatesProfileClientFailureWithoutQueryingRepositories() {
        when(profileClient.getStudentAcademicInfo()).thenThrow(new IllegalStateException("profile service unavailable"));

        assertThrows(IllegalStateException.class, subjectService::getAvailableSubjectsToEnroll);

        verifyNoInteractions(specializationRepository, subjectRepository);
    }

    @Test
    void resolvesSubjectNameById() {
        when(subjectRepository.findById(101L)).thenReturn(Optional.of(AcademicTestData.subjectWithId(
                101L, "Optics", AcademicTestData.specializationWithId(11L, "Physics",
                        AcademicTestData.faculty("Science")), 2)));

        assertEquals("Optics", subjectService.getSubjectNameById(101L));
    }

    @Test
    void rejectsSubjectNameResolutionForUnknownId() {
        when(subjectRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(SubjectNotFoundException.class, () -> subjectService.getSubjectNameById(404L));
    }

    @Test
    void resolvesSubjectIdByName() {
        when(subjectRepository.findByName("Optics"))
                .thenReturn(Optional.of(AcademicTestData.subjectWithId(101L, "Optics",
                        AcademicTestData.specializationWithId(11L, "Physics",
                                AcademicTestData.faculty("Science")), 2)));

        assertEquals(101L, subjectService.getSubjectIdByName("Optics"));
    }

    @Test
    void rejectsSubjectIdResolutionForUnknownName() {
        when(subjectRepository.findByName("Missing")).thenReturn(Optional.empty());

        assertThrows(SubjectNotFoundException.class, () -> subjectService.getSubjectIdByName("Missing"));
    }
}