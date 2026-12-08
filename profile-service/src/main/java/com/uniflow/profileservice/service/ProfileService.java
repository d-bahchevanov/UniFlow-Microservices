package com.uniflow.profileservice.service;


import com.uniflow.profileservice.dto.profile.response.StudentAcademicInfoDto;
import com.uniflow.profileservice.dto.profile.response.ProfessorFacultyContextDto;
import com.uniflow.profileservice.dto.profile.response.StudentProfileResponseDto;
import com.uniflow.profileservice.dto.update.request.AdminUpdateRequestDto;
import com.uniflow.profileservice.dto.update.response.AdminUpdateResponseDto;
import com.uniflow.profileservice.dto.profile.response.ProfessorProfileResponseDto;
import com.uniflow.profileservice.dto.profile.intr.ProfileResponseDto;
import com.uniflow.profileservice.dto.profile.request.ProfileRequestDto;
import com.uniflow.profileservice.kafka.event.UserRegisteredEvent;
import com.uniflow.profileservice.kafka.event.UserUpdateEvent;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;

public interface ProfileService extends UserDetailsService {
    List<StudentProfileResponseDto> viewStudentProfile(ProfileRequestDto studentRequestDto);
    List<ProfessorProfileResponseDto> viewProfessorProfile(ProfileRequestDto professorRequestDto);
    ProfileResponseDto viewProfileByUsername(String username);
    ProfileResponseDto viewProfile();
    void updateOwnProfile(UserUpdateEvent event);
    AdminUpdateResponseDto updateProfileByAdmin(String username, AdminUpdateRequestDto adminUpdateRequestDto);
    void createProfile(UserRegisteredEvent event);
    void deleteProfile(Long id);
    StudentAcademicInfoDto getStudentAcademicInfo();
    ProfessorFacultyContextDto getProfessorFacultyContext();
}
