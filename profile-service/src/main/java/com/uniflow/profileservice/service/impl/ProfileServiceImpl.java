package com.uniflow.profileservice.service.impl;
import com.uniflow.profileservice.client.AcademyClient;
import com.uniflow.profileservice.dto.profile.request.AcademicNames;
import com.uniflow.profileservice.dto.profile.request.FacultySpecializationValidationRequest;
import com.uniflow.profileservice.dto.profile.response.AdminProfileResponseDto;
import com.uniflow.profileservice.dto.profile.response.StudentAcademicInfoDto;
import com.uniflow.profileservice.dto.profile.response.ProfessorFacultyContextDto;
import com.uniflow.profileservice.dto.profile.response.StudentProfileResponseDto;
import com.uniflow.profileservice.dto.update.request.AdminUpdateRequestDto;
import com.uniflow.profileservice.dto.update.response.AdminUpdateResponseDto;
import com.uniflow.profileservice.dto.update.response.UpdateOwnProfileResponseDto;
import com.uniflow.profileservice.dto.profile.intr.ProfileResponseDto;
import com.uniflow.profileservice.dto.profile.request.ProfileRequestDto;
import com.uniflow.profileservice.dto.profile.response.ProfessorProfileResponseDto;
import com.uniflow.profileservice.enums.Role;
import com.uniflow.profileservice.exception.domain.ProfileAlreadyExistException;
import com.uniflow.profileservice.exception.domain.AccessDeniedException;
import com.uniflow.profileservice.exception.domain.ProfileNotFoundException;
import com.uniflow.profileservice.kafka.event.UserRegisteredEvent;
import com.uniflow.profileservice.kafka.event.UserUpdateEvent;
import com.uniflow.profileservice.model.Profile;
import com.uniflow.profileservice.repository.ProfileRepository;
import com.uniflow.profileservice.service.ProfileService;
import lombok.AllArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static org.springframework.security.core.userdetails.User.builder;

@Service
@AllArgsConstructor
public class ProfileServiceImpl implements ProfileService {
    private final ProfileRepository profileRepository;
    private final AcademyClient academyClient;
    @Override
    @Transactional
    public void createProfile(UserRegisteredEvent event) {
        profileRepository.findByUserId(event.userId())
                .ifPresent(profile -> {
                    throw new ProfileAlreadyExistException("Profile already exists for user");
                });
        Profile profile = new Profile(
                event.userId(),
                event.firstName(),
                event.lastName(),
                event.username(),
                event.email(),
                event.role()
        );
        profileRepository.save(profile);
    }

    @Override
    @Transactional
    public void deleteProfile(Long id) {
        profileRepository.deleteProfileByUserId(id);
    }

    @Override
    @Transactional
    public void updateOwnProfile(UserUpdateEvent event) {
        Profile profile = profileRepository.findByUserId(event.userId()).orElseThrow(() -> new ProfileNotFoundException("Profile does not exist."));
        if (event.firstName() != null) {
            profile.setFirstName(event.firstName());
        }
        if (event.lastName() != null) {
            profile.setLastName(event.lastName());
        }
    }
    @Override
    public StudentAcademicInfoDto getStudentAcademicInfo() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        String username = authentication.getName();

        Profile profile = profileRepository.findProfileByUsername(username)
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
        AcademicNames academicNames = getAcademicNames(null, profile.getSpecializationId());
        return new StudentAcademicInfoDto(
               academicNames.specializationName(),
                profile.getYearOfStudy()
        );
    }

    @Override
    public ProfessorFacultyContextDto getProfessorFacultyContext() {
        Authentication authentication = Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication());
        Profile profile = profileRepository.findProfileByUsername(authentication.getName())
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
        if (profile.getRole() != Role.PROFESSOR || profile.getFacultyId() == null) {
            throw new AccessDeniedException("Professor faculty context is unavailable");
        }
        return new ProfessorFacultyContextDto(profile.getFacultyId());
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        Profile profile = profileRepository.findProfileByUsername(username).orElseThrow(() -> new UsernameNotFoundException("No profile with this username"));
        return builder()
                .username(profile.getUsername())
                .password("")
                .authorities("ROLE_" + profile.getRole().name())
                .build();
    }

    @Override
    public List<StudentProfileResponseDto> viewStudentProfile(ProfileRequestDto profileRequestDto) {
        List<Profile> profiles = profileRepository.findAllByFirstNameAndLastName(profileRequestDto.getFirstName(), profileRequestDto.getLastName());
        if (profiles.isEmpty()) {
            throw new ProfileNotFoundException("No profiles found");
        }
        List<Profile> foundProfiles = profiles.stream().filter(p -> p.getRole() == Role.STUDENT).toList();
        if (foundProfiles.isEmpty()) {
            throw new ProfileNotFoundException("No such student");
        }
        return foundProfiles.stream()
                .map(p -> {
                    AcademicNames academicNames = getAcademicNames(p.getFacultyId(), p.getSpecializationId());
                    return new StudentProfileResponseDto(
                                p.getUserId(),
                                p.getUsername(),
                                p.getFirstName(),
                                p.getLastName(),
                                academicNames.facultyName(),
                                academicNames.specializationName(),
                                p.getYearOfStudy(),
                                p.getRole(),
                                p.getAcademicTitle()
                        );
                        })
                .toList();
    }

    @Override
    public List<ProfessorProfileResponseDto> viewProfessorProfile(ProfileRequestDto profileRequestDto) {
        List<Profile> profiles = profileRepository.findAllByFirstNameAndLastName(profileRequestDto.getFirstName(), profileRequestDto.getLastName());
        if (profiles.isEmpty()) {
            throw new ProfileNotFoundException("No profiles found");
        }
        List<Profile> foundProfiles = profiles.stream().filter(p -> p.getRole() == Role.PROFESSOR).toList();
        if (foundProfiles.isEmpty()) {
            throw new ProfileNotFoundException("No such professor");
        }
        return foundProfiles.stream()
                .map(p -> {
                    AcademicNames academicNames = getAcademicNames(p.getFacultyId(), null);
                    return new ProfessorProfileResponseDto(
                            p.getUsername(),
                            p.getFirstName(),
                            p.getLastName(),
                            academicNames.facultyName(),
                            p.getAcademicTitle(),
                            p.getRole()
                    );
                })
                .toList();
    }

    @Override
    public ProfileResponseDto viewProfileByUsername(String username) {
        Profile profile = profileRepository.findProfileByUsername(username).orElseThrow(() -> new ProfileNotFoundException("No profile with this username"));
        AcademicNames academicNames = getAcademicNames(profile.getFacultyId(), profile.getSpecializationId());
        String facultyName = academicNames.facultyName();
        String specializationName = academicNames.specializationName();
        if (profile.getRole() == Role.STUDENT) {
            return new StudentProfileResponseDto(profile.getUserId(), profile.getUsername(), profile.getFirstName(), profile.getLastName(), facultyName, specializationName, profile.getYearOfStudy(), profile.getRole(), profile.getAcademicTitle());
        }
        return new ProfessorProfileResponseDto(profile.getUsername(), profile.getFirstName(), profile.getLastName(), facultyName, profile.getAcademicTitle(), profile.getRole());
    }

    @Override
    public ProfileResponseDto viewProfile() {
        String username = Objects.requireNonNull(SecurityContextHolder.getContext()
                        .getAuthentication())
                .getName();

        Profile profile = profileRepository.findProfileByUsername(username)
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
        AcademicNames academicNames = getAcademicNames(profile.getFacultyId(), profile.getSpecializationId());
        String facultyName = academicNames.facultyName();
        String specializationName = academicNames.specializationName();
        if (profile.getRole() == Role.STUDENT) {
            return new StudentProfileResponseDto(profile.getUserId(), profile.getUsername(), profile.getFirstName(), profile.getLastName(), facultyName, specializationName, profile.getYearOfStudy(), profile.getRole(), profile.getAcademicTitle());
        }
        else if (profile.getRole() == Role.PROFESSOR) {
            return new ProfessorProfileResponseDto(profile.getUsername(), profile.getFirstName(), profile.getLastName(), facultyName, profile.getAcademicTitle(), profile.getRole());
        }
        return new AdminProfileResponseDto(profile.getUsername(), profile.getFirstName(), profile.getLastName(), profile.getRole());
}

@Override
public AdminUpdateResponseDto updateProfileByAdmin(String username, AdminUpdateRequestDto adminUpdateRequestDto) {
    Profile profile = profileRepository.findProfileByUsername(username).orElseThrow(() -> new ProfileNotFoundException("This profile does not exist"));
    Long effectiveFacultyId = academyClient.getFacultyIdByNameInternal(adminUpdateRequestDto.getFacultyName());
    if (adminUpdateRequestDto.getFacultyName()!= null) {
        academyClient.validateFaculty(effectiveFacultyId);
        profile.setFacultyId(effectiveFacultyId);
    }
    if (adminUpdateRequestDto.getSpecializationName() != null && profile.getRole() == Role.STUDENT) {
        Long specializationId = academyClient.getSpecializationIdByNameInternal(adminUpdateRequestDto.getSpecializationName());
        FacultySpecializationValidationRequest validationRequest = new FacultySpecializationValidationRequest(effectiveFacultyId, specializationId);
        academyClient.validateFacultySpecialization(validationRequest);
        profile.setSpecializationId(specializationId);
    }
    if (adminUpdateRequestDto.getYearOfStudy() != null && profile.getRole() == Role.STUDENT) {
        profile.setYearOfStudy(adminUpdateRequestDto.getYearOfStudy());
    }

    if (adminUpdateRequestDto.getAcademicTitle() != null) {
        profile.setAcademicTitle(adminUpdateRequestDto.getAcademicTitle());
    }

    profileRepository.save(profile);
    return new AdminUpdateResponseDto(profile.getFacultyId(), profile.getSpecializationId(), profile.getYearOfStudy(), profile.getAcademicTitle());
    }
    private AcademicNames getAcademicNames(Long facultyId, Long specializationId) {
        String facultyName = null;
        String specializationName = null;

        if (facultyId != null) {
            facultyName = academyClient.getFacultyNameByIdInternal(facultyId);
        }
        if (specializationId != null) {
            specializationName = academyClient.getSpecializationNameByIdInternal(specializationId);
        }

        return new AcademicNames(facultyName, specializationName);
    }
}
