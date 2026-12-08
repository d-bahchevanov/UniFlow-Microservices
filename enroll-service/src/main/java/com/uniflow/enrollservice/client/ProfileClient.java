package com.uniflow.enrollservice.client;

import com.uniflow.enrollservice.dto.client.StudentProfileResponseDto;
import com.uniflow.enrollservice.dto.client.ProfessorFacultyContextDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;


@FeignClient(
        name = "PROFILE",
        contextId = "enrollProfileClient",
        configuration = FeignConfig.class
)
public interface ProfileClient {
    @GetMapping("/api/profiles/me")
    StudentProfileResponseDto getStudentProfileInfo();

    @GetMapping("/api/profiles/me/faculty-context")
    ProfessorFacultyContextDto getProfessorFacultyContext();
}
