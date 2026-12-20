package com.ems.identity.controller;

import com.ems.dto.request.UserRequest;
import com.ems.dto.response.UserResponse;
import com.ems.identity.service.UserAdministrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserAdministrationService systemUserService;

    @GetMapping
    @PreAuthorize("hasAuthority('user.read')")
    public Page<UserResponse> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return systemUserService.getAllUsers(page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse create(@Valid @RequestBody UserRequest request) {

        return systemUserService.createUser(request);
    }

    @GetMapping("/public/{publicId}")
    @PreAuthorize("hasAuthority('user.read')")
    public UserResponse getByPublicId(@PathVariable UUID publicId) {
        return systemUserService.getUserByPublicId(publicId);
    }

    @PutMapping("/public/{publicId}")
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse updateByPublicId(
            @PathVariable UUID publicId,
            @Valid @RequestBody UserRequest request) {
        return systemUserService.updateUser(publicId, request);
    }

    @PostMapping("/public/{publicId}/enable")
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse enableByPublicId(@PathVariable UUID publicId) {
        return systemUserService.enableUser(publicId);
    }

    @PostMapping("/public/{publicId}/disable")
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse disableByPublicId(@PathVariable UUID publicId) {
        return systemUserService.disableUser(publicId);
    }

    @DeleteMapping("/public/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('user.manage')")
    public void deleteByPublicId(@PathVariable UUID publicId) {
        systemUserService.deleteUser(publicId);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request) {

        return systemUserService.updateUser(id, request);
    }

    @PostMapping("/{id}/enable")
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse enable(@PathVariable Long id) {

        return systemUserService.enableUser(id);
    }

    @PostMapping("/{id}/disable")
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse disable(@PathVariable Long id) {

        return systemUserService.disableUser(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('user.manage')")
    public void delete(@PathVariable Long id) {

        systemUserService.deleteUser(id);
    }
}
