package com.ems.security.service;

import com.ems.dto.request.LoginRequest;
import com.ems.dto.request.RegisterRequest;
import com.ems.dto.response.AuthResponse;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.exception.DuplicateResourceException;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {
    private static final String INVALID_CREDENTIALS =
            "Invalid credentials or account unavailable.";

    private final UserRepository userRepository;
    private final AccessRoleAssignmentService accessRoleAssignmentService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final SystemLogService systemLogService;
    private final LoginAttemptService loginAttemptService;

    @Override
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("Username already exists.");
        }
        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.ROLE_EMPLOYEE)
                .build();
        accessRoleAssignmentService.synchronizeBuiltInRole(user);
        userRepository.save(user);
        return AuthResponse.builder()
                .accessToken("User registered successfully")
                .tokenType("NONE")
                .build();
    }

    @Override
    public AuthResponse login(LoginRequest request, String clientIdentifier) {
        String username = request.getUsername();
        if (loginAttemptService.isAccountLocked(username)
                || loginAttemptService.isClientLocked(clientIdentifier)) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.getPassword()));
            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            loginAttemptService.loginSucceeded(username);
            String token = jwtService.generateToken(userDetails);
            return AuthResponse.builder().accessToken(token).tokenType("Bearer").build();
        } catch (AuthenticationException ex) {
            loginAttemptService.loginFailed(username, clientIdentifier);
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
    }

    @Override
    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BadCredentialsException("Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException(
                    "The new password must be different from the current one");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        systemLogService.saveLog(username, "USER", "CHANGE PASSWORD", "Password changed");
    }
}