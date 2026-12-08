package com.uniflow.profileservice.service.impl;

import com.uniflow.profileservice.ProfileTestData;
import com.uniflow.profileservice.client.AcademyClient;
import com.uniflow.profileservice.dto.profile.request.FacultySpecializationValidationRequest;
import com.uniflow.profileservice.dto.profile.request.ProfileRequestDto;
import com.uniflow.profileservice.dto.profile.response.AdminProfileResponseDto;
import com.uniflow.profileservice.dto.profile.response.StudentAcademicInfoDto;
import com.uniflow.profileservice.dto.profile.response.StudentProfileResponseDto;
import com.uniflow.profileservice.dto.update.request.AdminUpdateRequestDto;
import com.uniflow.profileservice.enums.AcademicTitle;
import com.uniflow.profileservice.enums.Role;
import com.uniflow.profileservice.exception.domain.ProfileAlreadyExistException;
import com.uniflow.profileservice.exception.domain.ProfileNotFoundException;
import com.uniflow.profileservice.kafka.event.UserRegisteredEvent;
import com.uniflow.profileservice.kafka.event.UserUpdateEvent;
import com.uniflow.profileservice.model.Profile;
import com.uniflow.profileservice.repository.ProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.uniflow.profileservice.ProfileTestData.profile;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Profile service business logic")
class ProfileServiceImplTest {
    @Mock
    private ProfileRepository profileRepository;
    @Mock
    private AcademyClient academyClient;
    @InjectMocks
    private ProfileServiceImpl profileService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("creates a profile from a user registration event")
    void givenUnregisteredUser_whenCreatingProfile_thenPersistsMappedProfile() {
        UserRegisteredEvent event = ProfileTestData.registeredUserEvent();
        when(profileRepository.findByUserId(42L)).thenReturn(Optional.empty());

        profileService.createProfile(event);

        ArgumentCaptor<Profile> profileCaptor = ArgumentCaptor.forClass(Profile.class);
        verify(profileRepository).save(profileCaptor.capture());
        Profile saved = profileCaptor.getValue();
        assertEquals(42L, saved.getUserId());
        assertEquals("Ada", saved.getFirstName());
        assertEquals("Lovelace", saved.getLastName());
        assertEquals("ada", saved.getUsername());
        assertEquals("ada@example.com", saved.getEmail());
        assertEquals(Role.STUDENT, saved.getRole());
    }

    @Test
    @DisplayName("rejects a registration event when the user already has a profile")
    void givenExistingUser_whenCreatingProfile_thenThrowsWithoutSaving() {
        when(profileRepository.findByUserId(42L)).thenReturn(Optional.of(profile(42L, Role.STUDENT)));

        assertThrows(ProfileAlreadyExistException.class, () -> profileService.createProfile(
                ProfileTestData.registeredUserEvent()));

        verify(profileRepository, never()).save(any(Profile.class));
    }

    @Test
    @DisplayName("deletes a profile by its identity-service user id")
    void givenUserId_whenDeletingProfile_thenDeletesByUserId() {
        profileService.deleteProfile(42L);

        verify(profileRepository).deleteProfileByUserId(42L);
    }

    @Test
    @DisplayName("updates only non-null first and last names from a user event")
    void givenPartialUserUpdate_whenUpdatingOwnProfile_thenPreservesOmittedName() {
        Profile profile = profile(42L, Role.STUDENT);
        when(profileRepository.findByUserId(42L)).thenReturn(Optional.of(profile));

        profileService.updateOwnProfile(new UserUpdateEvent(42L, "Augusta", null));

        assertEquals("Augusta", profile.getFirstName());
        assertEquals("Last", profile.getLastName());
        verify(profileRepository, never()).save(any(Profile.class));
    }

    @Test
    @DisplayName("reports a missing profile when consuming an update for an unknown user")
    void givenUnknownUser_whenUpdatingOwnProfile_thenThrowsNotFound() {
        when(profileRepository.findByUserId(404L)).thenReturn(Optional.empty());

        assertThrows(ProfileNotFoundException.class,
                () -> profileService.updateOwnProfile(new UserUpdateEvent(404L, "New", "Name")));
    }

    @Test
    @DisplayName("loads profile username and role as Spring Security user details")
    void givenKnownUsername_whenLoadingUserDetails_thenUsesProfileRole() {
        when(profileRepository.findProfileByUsername("professor")).thenReturn(Optional.of(profile(42L, Role.PROFESSOR)));

        var userDetails = profileService.loadUserByUsername("professor");

        assertEquals("professor", userDetails.getUsername());
        assertEquals(List.of("ROLE_PROFESSOR"), userDetails.getAuthorities().stream().map(Object::toString).toList());
        assertEquals("", userDetails.getPassword());
    }

    @Test
    @DisplayName("throws the security-specific not-found exception for an unknown username")
    void givenUnknownUsername_whenLoadingUserDetails_thenThrowsUsernameNotFound() {
        when(profileRepository.findProfileByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> profileService.loadUserByUsername("missing"));
    }

    @Test
    @DisplayName("returns student search results with faculty and specialization labels")
    void givenStudentSearchMatch_whenViewingStudents_thenMapsAcademicNames() {
        Profile student = profile(42L, Role.STUDENT);
        student.setFacultyId(8L);
        student.setSpecializationId(12L);
        student.setYearOfStudy(3);
        student.setAcademicTitle(AcademicTitle.BACHELOR);
        Profile professor = profile(43L, Role.PROFESSOR);
        when(profileRepository.findAllByFirstNameAndLastName("Ada", "Lovelace"))
                .thenReturn(List.of(student, professor));
        when(academyClient.getFacultyNameByIdInternal(8L)).thenReturn("Science");
        when(academyClient.getSpecializationNameByIdInternal(12L)).thenReturn("Mathematics");

        List<StudentProfileResponseDto> results = profileService.viewStudentProfile(new ProfileRequestDto("Ada", "Lovelace"));

        assertEquals(1, results.size());
        assertEquals("Science", results.getFirst().getFacultyName());
        assertEquals("Mathematics", results.getFirst().getSpecializationName());
        assertEquals(3, results.getFirst().getYearOfStudy());
        assertEquals(AcademicTitle.BACHELOR, results.getFirst().getAcademicTitle());
    }

    @Test
    @DisplayName("distinguishes no matching profiles from matches that have no student role")
    void givenNoStudentCandidates_whenViewingStudents_thenThrowsNotFoundForEachSearchOutcome() {
        ProfileRequestDto request = new ProfileRequestDto("Ada", "Lovelace");
        when(profileRepository.findAllByFirstNameAndLastName("Ada", "Lovelace"))
                .thenReturn(List.of()).thenReturn(List.of(profile(43L, Role.PROFESSOR)));

        assertThrows(ProfileNotFoundException.class, () -> profileService.viewStudentProfile(request));
        assertThrows(ProfileNotFoundException.class, () -> profileService.viewStudentProfile(request));

        verifyNoInteractions(academyClient);
    }

    @Test
    @DisplayName("returns academic info for the authenticated student")
    void givenAuthenticatedStudent_whenGettingAcademicInfo_thenReturnsSpecializationAndYear() {
        Profile student = profile(42L, Role.STUDENT);
        student.setSpecializationId(12L);
        student.setYearOfStudy(2);
        when(profileRepository.findProfileByUsername("ada")).thenReturn(Optional.of(student));
        when(academyClient.getSpecializationNameByIdInternal(12L)).thenReturn("Mathematics");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("ada", "", List.of()));

        StudentAcademicInfoDto result = profileService.getStudentAcademicInfo();

        assertEquals("Mathematics", result.getSpecializationName());
        assertEquals(2, result.getYearOfStudy());
    }

    @Test
    @DisplayName("returns a student response when looking up a profile by username")
    void givenStudentUsername_whenViewingProfile_thenReturnsStudentDtoAndAcademicNames() {
        Profile student = profile(42L, Role.STUDENT);
        student.setFacultyId(8L);
        student.setSpecializationId(12L);
        when(profileRepository.findProfileByUsername("ada")).thenReturn(Optional.of(student));
        when(academyClient.getFacultyNameByIdInternal(8L)).thenReturn("Science");
        when(academyClient.getSpecializationNameByIdInternal(12L)).thenReturn("Mathematics");

        var result = profileService.viewProfileByUsername("ada");

        assertInstanceOf(StudentProfileResponseDto.class, result);
        assertEquals("Science", ((StudentProfileResponseDto) result).getFacultyName());
        assertEquals("Mathematics", ((StudentProfileResponseDto) result).getSpecializationName());
    }

    @Test
    @DisplayName("returns a minimal admin response for the authenticated admin profile")
    void givenAuthenticatedAdmin_whenViewingOwnProfile_thenDoesNotResolveAcademicNames() {
        Profile admin = profile(42L, Role.ADMIN);
        when(profileRepository.findProfileByUsername("root")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("root", "", List.of()));

        var result = profileService.viewProfile();

        assertInstanceOf(AdminProfileResponseDto.class, result);
        assertEquals("root", ((AdminProfileResponseDto) result).getUsername());
        verifyNoInteractions(academyClient);
    }

    @Test
    @DisplayName("validates faculty and faculty-specialization before persisting admin changes")
    void givenStudentAndAcademicChanges_whenUpdatingByAdmin_thenValidatesAndSavesChanges() {
        Profile student = profile(42L, Role.STUDENT);
        when(profileRepository.findProfileByUsername("ada")).thenReturn(Optional.of(student));
        when(academyClient.getFacultyIdByNameInternal("Science")).thenReturn(8L);
        when(academyClient.getSpecializationIdByNameInternal("Mathematics")).thenReturn(12L);
        AdminUpdateRequestDto request = new AdminUpdateRequestDto("Science", "Mathematics", 4, AcademicTitle.BACHELOR);

        var result = profileService.updateProfileByAdmin("ada", request);

        verify(academyClient).validateFaculty(8L);
        ArgumentCaptor<FacultySpecializationValidationRequest> validationCaptor =
                ArgumentCaptor.forClass(FacultySpecializationValidationRequest.class);
        verify(academyClient).validateFacultySpecialization(validationCaptor.capture());
        assertEquals(8L, validationCaptor.getValue().getFacultyId());
        assertEquals(12L, validationCaptor.getValue().getSpecializationId());
        verify(profileRepository).save(student);
        assertEquals(8L, result.getFacultyId());
        assertEquals(12L, result.getSpecializationId());
        assertEquals(4, result.getYearOfStudy());
        assertEquals(AcademicTitle.BACHELOR, result.getAcademicTitle());
    }

    @Test
    @DisplayName("does not persist profile changes when academic validation fails")
    void givenInvalidFaculty_whenUpdatingByAdmin_thenPropagatesUpstreamFailure() {
        when(profileRepository.findProfileByUsername("ada")).thenReturn(Optional.of(profile(42L, Role.STUDENT)));
        when(academyClient.getFacultyIdByNameInternal("Unknown")).thenReturn(404L);
        org.mockito.Mockito.doThrow(new IllegalArgumentException("unknown faculty"))
                .when(academyClient).validateFaculty(404L);

        assertThrows(IllegalArgumentException.class, () -> profileService.updateProfileByAdmin("ada",
                new AdminUpdateRequestDto("Unknown", null, null, null)));

        verify(profileRepository, never()).save(any(Profile.class));
    }

    @Test
    @DisplayName("fails profile lookup with a domain not-found exception")
    void givenUnknownProfile_whenViewingByUsername_thenThrowsNotFound() {
        when(profileRepository.findProfileByUsername("missing")).thenReturn(Optional.empty());

        assertThrows(ProfileNotFoundException.class, () -> profileService.viewProfileByUsername("missing"));
    }

}