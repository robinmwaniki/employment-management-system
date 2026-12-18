package com.ems.controller;

import com.ems.dto.request.ChangePasswordRequest;
import com.ems.dto.request.LoginRequest;
import com.ems.dto.request.RegisterRequest;
import com.ems.dto.response.AuthResponse;
import com.ems.dto.response.MeResponse;
import com.ems.entity.User;
import com.ems.repository.UserRepository;
import com.ems.security.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;
    private final UserRepository userRepository;

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        // Only the direct socket peer is trusted. Forwarded headers require an
        // explicit trusted-proxy configuration and are intentionally ignored.
        return userService.login(request, servletRequest.getRemoteAddr());
    }

    /** Compatibility overload for direct controller tests and callers. */
    public AuthResponse login(LoginRequest request) {
        return userService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('user.manage')")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @GetMapping("/me")
    public MeResponse me(Authentication authentication) {
        User user = userRepository.findWithAccessControlByUsername(authentication.getName())
                .orElseThrow();
        Set<String> permissions = user.getAccessRoles() == null
                ? Set.of()
                : user.getAccessRoles().stream()
                        .filter(role -> role.getBundles() != null)
                        .flatMap(role -> role.getBundles().stream())
                        .filter(bundle -> bundle.getPermissions() != null)
                        .flatMap(bundle -> bundle.getPermissions().stream())
                        .map(permission -> permission.getCode())
                        .collect(Collectors.toCollection(TreeSet::new));
        MeResponse.MeResponseBuilder builder = MeResponse.builder()
                .userId(user.getId())
                .userPublicId(user.getPublicId())
                .username(user.getUsername())
                .role(user.getRole().name())
                .permissions(permissions);
        if (user.getEmployee() != null) {
            builder.employeeId(user.getEmployee().getId())
                    .employeePublicId(user.getEmployee().getPublicId())
                    .firstName(user.getEmployee().getFirstName())
                    .lastName(user.getEmployee().getLastName())
                    .profilePhoto(user.getEmployee().getProfilePhoto());
        }
        return builder.build();
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("New password and confirmation do not match");
        }
        userService.changePassword(authentication.getName(),
                request.getCurrentPassword(), request.getNewPassword());
    }
}