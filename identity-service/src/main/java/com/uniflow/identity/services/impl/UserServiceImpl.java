package com.uniflow.identity.services.impl;
import com.uniflow.identity.dto.*;
import com.uniflow.identity.exception.domain.*;
import com.uniflow.identity.kafka.event.UserRegisteredEvent;
import com.uniflow.identity.kafka.event.UserUpdateEvent;
import com.uniflow.identity.kafka.producer.UserDeletedEventProducer;
import com.uniflow.identity.kafka.producer.UserRegisteredEventProducer;
import com.uniflow.identity.kafka.producer.UserUpdateEventProducer;
import com.uniflow.identity.model.User;
import com.uniflow.identity.repository.UserRepository;
import com.uniflow.identity.security.jwt.service.JwtService;
import com.uniflow.identity.services.UserService;
import lombok.AllArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Objects;

import static org.springframework.security.core.userdetails.User.builder;

@AllArgsConstructor
@Service
public class UserServiceImpl implements UserService, UserDetailsService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserRegisteredEventProducer eventRegistrationProducer;
    private final UserDeletedEventProducer userDeletedEventProducer;
    private final UserUpdateEventProducer userUpdateEventProducer;
    @Override
    @Transactional
    public ResponseUserDto createUser(CreateRequestUserDto dto) {
            if (userRepository.existsByEmail(dto.getEmail())) {
                throw new ExistingEmailException("User with this email already exists");
            } else if (userRepository.existsByUsername(dto.getUsername())) {
             throw new ExistingUsernameException("User with this username already exists");
        }
            User user = new User(dto.getFirstName(), dto.getLastName(), dto.getEmail(), dto.getUsername(),
                    passwordEncoder.encode(dto.getPassword()), dto.getAge(), dto.getPhoneNumber(), dto.getRole());
        userRepository.save(user);

        UserRegisteredEvent event = new UserRegisteredEvent(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getUsername(),
                user.getEmail(),
                user.getRole()
        );
        eventRegistrationProducer.sendUserRegisteredEvent(event);
        return new ResponseUserDto(user.getEmail(), user.getUsername());
    }

    @Override
    public ResponseUserDto getUserById(Long id) {
       User user = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException("No user with this ID"));
           return new ResponseUserDto(user.getEmail(), user.getUsername());
    }
    @Override
    public List<ResponseUserDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(u -> new ResponseUserDto(u.getEmail(), u.getUsername())).toList();
    }

    @Override
    public LoginResponseDto login(LoginRequestUserDto loginRequestUserDto) {
        User user = userRepository.findUserByUsername(loginRequestUserDto.getUsername())
                .orElseThrow(() -> new UserNotFoundException("No user with this username"));
        if (!passwordEncoder.matches(loginRequestUserDto.getPassword(),user.getPassword())) {
            throw new WrongPasswordException("Wrong password");
        }
        String token = jwtService.generateToken(user);
        return new LoginResponseDto(token);
    }

    @Override
    @Transactional
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new UserNotFoundException("No such user exists");
        }
        userRepository.deleteUserById(id);
        userDeletedEventProducer.sendUserDeletedEvent(id);
    }

    @Override
    @Transactional
    public void deleteUserByUsername(String username) {
        User user = userRepository.findUserByUsername(username).orElseThrow(() -> new UserNotFoundException("No user with this username"));
        userRepository.deleteUserByUsername(username);
        userDeletedEventProducer.sendUserDeletedEvent(user.getId());
    }

    @Override
    public ResponseUserDto getUserByUsername(String username) {
        User user = userRepository.findUserByUsername(username).orElseThrow(() -> new UserNotFoundException("No user with this username"));
        return new ResponseUserDto(user.getEmail(), user.getUsername());
    }

    @Override
    public UpdateProfileResponseDto updateOwnProfile(UpdateProfileRequestDto updateProfileRequestDto) {
        String username = Objects.requireNonNull(SecurityContextHolder.getContext()
                        .getAuthentication())
                .getName();
        User user = userRepository.findUserByUsername(username)
                .orElseThrow(() -> new UserNotFoundException("This user does not exist"));
        String message = "Password has not been changed.";
        boolean changeEvent = false;
        boolean change = false;
        if (updateProfileRequestDto.getFirstName() != null && !updateProfileRequestDto.getFirstName().equals(user.getFirstName())) {
            user.setFirstName(updateProfileRequestDto.getFirstName());
            changeEvent = true;
        }
        if (updateProfileRequestDto.getLastName() != null && !updateProfileRequestDto.getLastName().equals(user.getLastName())) {
            user.setLastName(updateProfileRequestDto.getLastName());
            changeEvent = true;
        }
        if (updateProfileRequestDto.getPassword() != null && !passwordEncoder.matches(updateProfileRequestDto.getPassword(), user.getPassword())) {
            user.setPassword(passwordEncoder.encode(updateProfileRequestDto.getPassword()));
            message = "Password has been changed.";
            change = true;
        }
        if (updateProfileRequestDto.getPhoneNumber() != null && !user.getPhoneNumber().equals(updateProfileRequestDto.getPhoneNumber())) {
            user.setPhoneNumber(updateProfileRequestDto.getPhoneNumber());
            change = true;
        }
        if (change || changeEvent) {
            userRepository.save(user);
            if (changeEvent) {
                UserUpdateEvent event = new UserUpdateEvent(
                        user.getId(),
                        user.getFirstName(),
                        user.getLastName()
                );
                userUpdateEventProducer.sendUserUpdateEvent(event);
            }
            return new UpdateProfileResponseDto(
                    user.getFirstName(),
                    user.getLastName(),
                    message,
                    user.getPhoneNumber()
            );
        }
        return new UpdateProfileResponseDto("No change", "No change", "No change", "No change");
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
       User user = userRepository.findUserByUsername(username).orElseThrow(() -> new UserNotFoundException("No user with this username"));
       return builder()
               .username(user.getUsername())
               .password(user.getPassword())
               .authorities("ROLE_" + user.getRole().name())
               .build();
    }
}
