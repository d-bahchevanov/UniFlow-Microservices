package com.uniflow.identity.controller;

import com.uniflow.identity.dto.*;
import com.uniflow.identity.services.UserService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@AllArgsConstructor
public class UserController {
    private final UserService userService;
    @PreAuthorize(value = "hasRole('ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<ResponseUserDto> createUser(@Valid @RequestBody CreateRequestUserDto userDto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(userDto));
    }
    @PutMapping("/me/update")
    public ResponseEntity<UpdateProfileResponseDto> updateOwnProfile(@Valid @RequestBody UpdateProfileRequestDto profileRequestDto) {
        return ResponseEntity.ok(userService.updateOwnProfile(profileRequestDto));
    }
    @PreAuthorize(value = "hasRole('ADMIN')")
    @GetMapping("/get/id/{id}")
    public ResponseEntity<ResponseUserDto> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }
    @PreAuthorize(value = "hasRole('ADMIN')")
    @GetMapping("/get/username/{username}")
    public ResponseEntity<ResponseUserDto> getUserByUsername(@PathVariable String username) {
        return ResponseEntity.ok(userService.getUserByUsername(username));
    }
    @PreAuthorize(value = "hasRole('ADMIN')")
    @GetMapping("/list")
    public ResponseEntity<List<ResponseUserDto>> listUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }
    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestUserDto userDto) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(userService.login(userDto));
    }
    @PreAuthorize(value = "hasRole('ADMIN')")
    @DeleteMapping("/delete/id/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
    @PreAuthorize(value = "hasRole('ADMIN')")
    @DeleteMapping("/delete/username/{username}")
    public ResponseEntity<Void> deleteUser(@PathVariable String username) {
        userService.deleteUserByUsername(username);
        return ResponseEntity.noContent().build();
    }
}
