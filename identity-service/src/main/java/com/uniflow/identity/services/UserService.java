package com.uniflow.identity.services;

import com.uniflow.identity.dto.*;
import com.uniflow.identity.enums.Role;
import org.springframework.security.core.userdetails.UserDetailsService;


import java.util.List;
public interface UserService extends UserDetailsService {
    ResponseUserDto createUser(CreateRequestUserDto dto);
    ResponseUserDto getUserById(Long id);
    List<ResponseUserDto> getAllUsers();
    LoginResponseDto login(LoginRequestUserDto dto);
    void deleteUser(Long id);
    void deleteUserByUsername(String username);
    ResponseUserDto getUserByUsername(String username);
    UpdateProfileResponseDto updateOwnProfile(UpdateProfileRequestDto updateProfileRequestDto);
}
