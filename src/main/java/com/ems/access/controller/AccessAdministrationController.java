package com.ems.access.controller;

import com.ems.dto.request.AccessBundleRequest;
import com.ems.dto.request.AccessRoleRequest;
import com.ems.dto.request.AssignAccessRolesRequest;
import com.ems.dto.response.AccessBundleResponse;
import com.ems.dto.response.AccessRoleResponse;
import com.ems.dto.response.PermissionResponse;
import com.ems.security.service.AccessAdministrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/access")
@RequiredArgsConstructor
public class AccessAdministrationController {

    private final AccessAdministrationService accessAdministrationService;

    @GetMapping("/permissions")
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<PermissionResponse> getPermissions() {
        return accessAdministrationService.getPermissions();
    }

    @GetMapping("/bundles")
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<AccessBundleResponse> getBundles() {
        return accessAdministrationService.getBundles();
    }

    @PostMapping("/bundles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('access.manage')")
    public AccessBundleResponse createBundle(@Valid @RequestBody AccessBundleRequest request) {
        return accessAdministrationService.createBundle(request);
    }

    @PutMapping("/bundles/{id}")
    @PreAuthorize("hasAuthority('access.manage')")
    public AccessBundleResponse updateBundle(
            @PathVariable Long id,
            @Valid @RequestBody AccessBundleRequest request) {
        return accessAdministrationService.updateBundle(id, request);
    }

    @GetMapping("/bundles/by-public-id/{publicId}")
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public AccessBundleResponse getBundleByPublicId(@PathVariable UUID publicId) {
        return accessAdministrationService.getBundle(publicId);
    }

    @PutMapping("/bundles/by-public-id/{publicId}")
    @PreAuthorize("hasAuthority('access.manage')")
    public AccessBundleResponse updateBundleByPublicId(@PathVariable UUID publicId,
            @Valid @RequestBody AccessBundleRequest request) {
        return accessAdministrationService.updateBundle(publicId, request);
    }

    @DeleteMapping("/bundles/by-public-id/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteBundleByPublicId(@PathVariable UUID publicId) {
        accessAdministrationService.deleteBundle(publicId);
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<AccessRoleResponse> getRoles() {
        return accessAdministrationService.getRoles();
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('access.manage')")
    public AccessRoleResponse createRole(@Valid @RequestBody AccessRoleRequest request) {
        return accessAdministrationService.createRole(request);
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('access.manage')")
    public AccessRoleResponse updateRole(
            @PathVariable Long id,
            @Valid @RequestBody AccessRoleRequest request) {
        return accessAdministrationService.updateRole(id, request);
    }

    @GetMapping("/roles/by-public-id/{publicId}")
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public AccessRoleResponse getRoleByPublicId(@PathVariable UUID publicId) {
        return accessAdministrationService.getRole(publicId);
    }

    @PutMapping("/roles/by-public-id/{publicId}")
    @PreAuthorize("hasAuthority('access.manage')")
    public AccessRoleResponse updateRoleByPublicId(@PathVariable UUID publicId,
            @Valid @RequestBody AccessRoleRequest request) {
        return accessAdministrationService.updateRole(publicId, request);
    }

    @DeleteMapping("/roles/by-public-id/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteRoleByPublicId(@PathVariable UUID publicId) {
        accessAdministrationService.deleteRole(publicId);
    }

    @DeleteMapping("/bundles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteBundle(@PathVariable Long id) {
        accessAdministrationService.deleteBundle(id);
    }

    @DeleteMapping("/roles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteRole(@PathVariable Long id) {
        accessAdministrationService.deleteRole(id);
    }

    @GetMapping("/users/{userPublicId}/roles")
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<AccessRoleResponse> getUserRoles(@PathVariable UUID userPublicId) {
        return accessAdministrationService.getUserRoles(userPublicId);
    }

    @PutMapping("/users/{userPublicId}/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('access.manage')")
    public void assignCustomRoles(
            @PathVariable UUID userPublicId,
            @Valid @RequestBody AssignAccessRolesRequest request) {
        accessAdministrationService.assignCustomRoles(userPublicId, request.roleIds(), request.rolePublicIds());
    }
}
