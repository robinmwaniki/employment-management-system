package com.ems.identity.controller;

import com.ems.dto.request.ChangePasswordRequest;
import com.ems.dto.request.LoginRequest;
import com.ems.dto.request.RegisterRequest;
import com.ems.dto.response.AuthResponse;
import com.ems.dto.response.MeResponse;
import com.ems.security.service.UserService;
import com.ems.identity.service.IdentityProfileService;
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


@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final IdentityProfileService identityProfileService;

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request) {

        return userService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('user.manage')")
    public AuthResponse register(
            @Valid @RequestBody RegisterRequest request) {

        return userService.register(request);
    }

    /**
     * Returns the signed-in user's identity and effective permissions. The
     * permission set is loaded from persisted access-role and bundle
     * assignments; the client cannot supply or modify these values.
     */
    @GetMapping("/me")
    public MeResponse me(Authentication authentication) {

        return identityProfileService.getCurrentUser(authentication.getName());
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request) {

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException(
                    "New password and confirmation do not match");
        }

        userService.changePassword(
                authentication.getName(),
                request.getCurrentPassword(),
                request.getNewPassword());
    }
}
