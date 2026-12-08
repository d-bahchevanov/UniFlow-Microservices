package com.uniflow.profileservice.service.impl;

import com.uniflow.profileservice.ProfileTestData;
import com.uniflow.profileservice.client.AcademyClient;
import com.uniflow.profileservice.enums.Role;
import com.uniflow.profileservice.exception.domain.AccessDeniedException;
import com.uniflow.profileservice.model.Profile;
import com.uniflow.profileservice.repository.ProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProfessorFacultyContextTest {
    private final ProfileRepository profileRepository = mock(ProfileRepository.class);
    private final ProfileServiceImpl profileService = new ProfileServiceImpl(profileRepository, mock(AcademyClient.class));

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsOnlyAuthenticatedProfessorsFacultyId() {
        Profile profile = ProfileTestData.profile(7L, Role.PROFESSOR);
        profile.setFacultyId(12L);
        when(profileRepository.findProfileByUsername("professor")).thenReturn(Optional.of(profile));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("professor", "", List.of()));

        assertEquals(12L, profileService.getProfessorFacultyContext().getFacultyId());
    }

    @Test
    void refusesFacultyContextForNonProfessor() {
        Profile profile = ProfileTestData.profile(8L, Role.STUDENT);
        profile.setFacultyId(12L);
        when(profileRepository.findProfileByUsername("student")).thenReturn(Optional.of(profile));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("student", "", List.of()));

        assertThrows(AccessDeniedException.class, profileService::getProfessorFacultyContext);
    }
}