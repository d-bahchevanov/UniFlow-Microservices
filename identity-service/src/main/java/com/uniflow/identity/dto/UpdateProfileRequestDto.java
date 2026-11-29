package com.uniflow.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UpdateProfileRequestDto {
    private String firstName;
    private String lastName;
    private String password;
    private String phoneNumber;
}
