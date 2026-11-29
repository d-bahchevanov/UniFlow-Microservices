package com.uniflow.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UpdateProfileResponseDto {
    private String firstName;
    private String lastName;
    private String message;
    private String phoneNumber;
}
