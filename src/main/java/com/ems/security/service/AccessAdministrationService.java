package com.ems.security.service;

import com.ems.dto.request.AccessBundleRequest;
import com.ems.dto.request.AccessRoleRequest;
import com.ems.dto.response.AccessBundleResponse;
import com.ems.dto.response.AccessRoleResponse;
import com.ems.dto.response.PermissionResponse;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Permission;
import com.ems.entity.User;
import com.ems.exception.DuplicateResourceException;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class AccessAdministrationService {

    private static final String ADMINISTRATOR_BUNDLE = "ADMINISTRATOR_FULL_ACCESS";

    private final PermissionRepository permissionRepository;
    private final AccessBundleRepository accessBundleRepository;
    private final AccessRoleRepository accessRoleRepository;
    private final UserRepository userRepository;
    private final SystemLogService systemLogService;

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<PermissionResponse> getPermissions() {
        return permissionRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(Permission::getCode))
                .map(permission -> new PermissionResponse(
                        permission.getCode(),
                        permission.getDomain(),
                        permission.getAction(),
                        permission.getDescription()))
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<AccessBundleResponse> getBundles() {
        return accessBundleRepository.findAll().stream()
                .map(this::toBundleResponse)
                .sorted(java.util.Comparator.comparing(AccessBundleResponse::code))
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<AccessRoleResponse> getRoles() {
        return accessRoleRepository.findAll().stream()
                .map(this::toRoleResponse)
                .sorted(java.util.Comparator.comparing(AccessRoleResponse::code))
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public AccessBundleResponse getBundle(UUID publicId) {
        return accessBundleRepository.findWithPermissionsByPublicId(publicId)
                .map(this::toBundleResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Access bundle not found."));
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public AccessBundleResponse createBundle(AccessBundleRequest request) {
        if (accessBundleRepository.existsByCode(request.code())) {
            throw new DuplicateResourceException("Access bundle code already exists.");
        }

        Set<Permission> permissions = resolvePermissions(request.permissionCodes());
        AccessBundle bundle = new AccessBundle();
        bundle.setCode(request.code());
        bundle.setName(request.name());
        bundle.setDescription(request.description());
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);

        AccessBundle saved = accessBundleRepository.saveAndFlush(bundle);
        systemLogService.saveSecurityAuditLog(null, null, "CREATE ACCESS BUNDLE",
                "Created bundle " + saved.getCode()
                        + "; permissions=" + permissionCodes(permissions));
        return toBundleResponse(saved);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public AccessBundleResponse updateBundle(UUID publicId, AccessBundleRequest request) {
        AccessBundle bundle = accessBundleRepository.findWithPermissionsByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Access bundle not found."));
        return updateBundleEntity(bundle, request);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public AccessBundleResponse updateBundle(Long id, AccessBundleRequest request) {
        AccessBundle bundle = accessBundleRepository.findWithPermissionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Access bundle not found."));
        return updateBundleEntity(bundle, request);
    }

    private AccessBundleResponse updateBundleEntity(AccessBundle bundle, AccessBundleRequest request) {
        requireCustom(bundle.isBuiltIn(), "Built-in access bundles cannot be modified.");
        requireBundleNotAssignedToCurrentActor(bundle);
        requireSameCode(bundle.getCode(), request.code());

        Set<String> before = permissionCodes(bundle.getPermissions());
        Set<Permission> permissions = resolvePermissions(request.permissionCodes());
        bundle.setName(request.name());
        bundle.setDescription(request.description());
        bundle.setPermissions(permissions);

        AccessBundle saved = accessBundleRepository.saveAndFlush(bundle);
        systemLogService.saveSecurityAuditLog(null, null, "UPDATE ACCESS BUNDLE",
                "Updated bundle " + saved.getCode()
                        + "; permissions before=" + before
                        + "; after=" + permissionCodes(permissions));
        return toBundleResponse(saved);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public AccessRoleResponse getRole(UUID publicId) {
        return accessRoleRepository.findWithBundlesByPublicId(publicId)
                .map(this::toRoleResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Access role not found."));
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public AccessRoleResponse createRole(AccessRoleRequest request) {
        if (accessRoleRepository.existsByCode(request.code())) {
            throw new DuplicateResourceException("Access role code already exists.");
        }

        Set<AccessBundle> bundles = resolveBundles(request.bundleIds(), request.bundlePublicIds());
        requireNoAdministratorBundle(bundles);
        AccessRole role = new AccessRole();
        role.setCode(request.code());
        role.setName(request.name());
        role.setDescription(request.description());
        role.setBuiltIn(false);
        role.setBundles(bundles);

        AccessRole saved = accessRoleRepository.saveAndFlush(role);
        systemLogService.saveSecurityAuditLog(null, null, "CREATE ACCESS ROLE",
                "Created role " + saved.getCode() + "; bundles=" + bundleCodes(bundles));
        return toRoleResponse(saved);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public AccessRoleResponse updateRole(UUID publicId, AccessRoleRequest request) {
        AccessRole role = accessRoleRepository.findWithBundlesByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Access role not found."));
        return updateRoleEntity(role, request);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public AccessRoleResponse updateRole(Long id, AccessRoleRequest request) {
        AccessRole role = accessRoleRepository.findWithBundlesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Access role not found."));
        return updateRoleEntity(role, request);
    }

    private AccessRoleResponse updateRoleEntity(AccessRole role, AccessRoleRequest request) {
        requireCustom(role.isBuiltIn(), "Built-in access roles cannot be modified.");
        requireNotAssignedToCurrentActor(role);
        requireSameCode(role.getCode(), request.code());

        Set<String> before = bundleCodes(role.getBundles());
        Set<AccessBundle> bundles = resolveBundles(request.bundleIds(), request.bundlePublicIds());
        requireNoAdministratorBundle(bundles);
        role.setName(request.name());
        role.setDescription(request.description());
        role.setBundles(bundles);

        AccessRole saved = accessRoleRepository.saveAndFlush(role);
        systemLogService.saveSecurityAuditLog(null, null, "UPDATE ACCESS ROLE",
                "Updated role " + saved.getCode()
                        + "; bundles before=" + before
                        + "; after=" + bundleCodes(bundles));
        return toRoleResponse(saved);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteBundle(UUID publicId) {
        AccessBundle bundle = accessBundleRepository.findWithPermissionsByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Access bundle not found."));
        deleteBundleEntity(bundle);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteBundle(Long id) {
        AccessBundle bundle = accessBundleRepository.findWithPermissionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Access bundle not found."));
        deleteBundleEntity(bundle);
    }

    private void deleteBundleEntity(AccessBundle bundle) {
        requireCustom(bundle.isBuiltIn(), "Built-in access bundles cannot be deleted.");
        if (accessRoleRepository.isBundleAssignedToRole(bundle.getId())) {
            throw new IllegalArgumentException("Remove this bundle from all roles before deleting it.");
        }

        String code = bundle.getCode();
        Set<String> permissions = permissionCodes(bundle.getPermissions());
        accessBundleRepository.delete(bundle);
        systemLogService.saveSecurityAuditLog(null, null, "DELETE ACCESS BUNDLE",
                "Deleted bundle " + code + "; permissions=" + permissions);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteRole(UUID publicId) {
        AccessRole role = accessRoleRepository.findWithBundlesByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Access role not found."));
        deleteRoleEntity(role);
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public void deleteRole(Long id) {
        AccessRole role = accessRoleRepository.findWithBundlesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Access role not found."));
        deleteRoleEntity(role);
    }

    private void deleteRoleEntity(AccessRole role) {
        requireCustom(role.isBuiltIn(), "Built-in access roles cannot be deleted.");
        if (userRepository.isAccessRoleAssignedToUser(role.getId())) {
            throw new IllegalArgumentException("Remove this role from all users before deleting it.");
        }

        String code = role.getCode();
        Set<String> bundles = bundleCodes(role.getBundles());
        accessRoleRepository.delete(role);
        systemLogService.saveSecurityAuditLog(null, null, "DELETE ACCESS ROLE",
                "Deleted role " + code + "; bundles=" + bundles);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('access.read', 'access.manage')")
    public List<AccessRoleResponse> getUserRoles(UUID userPublicId) {
        User user = userRepository.findWithAccessControlByPublicId(userPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return user.getAccessRoles().stream()
                .map(this::toRoleResponse)
                .sorted(java.util.Comparator.comparing(AccessRoleResponse::code))
                .toList();
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public void assignCustomRoles(UUID userPublicId, Set<Long> roleIds) {
        assignCustomRoles(userPublicId, roleIds, Set.of());
    }

    @PreAuthorize("hasAuthority('access.manage')")
    public void assignCustomRoles(UUID userPublicId, Set<Long> roleIds, Set<UUID> rolePublicIds) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User target = userRepository.findWithAccessControlByPublicId(userPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (authentication != null && target.getUsername().equals(authentication.getName())) {
            throw new IllegalArgumentException("Administrators cannot change their own access assignments.");
        }

        Set<Long> requestedIds = roleIds == null ? Set.of() : roleIds;
        Set<UUID> requestedPublicIds = rolePublicIds == null ? Set.of() : rolePublicIds;
        List<AccessRole> selectedById = accessRoleRepository.findAllById(requestedIds);
        List<AccessRole> selectedByPublicId = requestedPublicIds.isEmpty()
                ? List.of() : accessRoleRepository.findAllByPublicIdIn(requestedPublicIds);
        Set<AccessRole> selectedSet = new LinkedHashSet<>(selectedById);
        selectedSet.addAll(selectedByPublicId);
        List<AccessRole> selected = List.copyOf(selectedSet);
        if (selectedById.size() != requestedIds.size()
                || selectedByPublicId.size() != requestedPublicIds.size()
                || selected.size() != requestedIds.size() + requestedPublicIds.size()) {
            throw new ResourceNotFoundException("One or more access roles were not found.");
        }
        if (selected.stream().anyMatch(AccessRole::isBuiltIn)) {
            throw new IllegalArgumentException("Built-in roles are managed through the compatibility role and cannot be assigned here.");
        }

        Set<String> before = target.getAccessRoles().stream()
                .filter(AccessRole::isBuiltIn)
                .map(AccessRole::getCode)
                .collect(Collectors.toCollection(TreeSet::new));
        before.addAll(target.getAccessRoles().stream()
                .filter(role -> !role.isBuiltIn())
                .map(AccessRole::getCode)
                .toList());

        Set<AccessRole> assignments = target.getAccessRoles().stream()
                .filter(AccessRole::isBuiltIn)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        assignments.addAll(selected);
        target.setAccessRoles(assignments);
        userRepository.saveAndFlush(target);

        Set<String> after = assignments.stream().map(AccessRole::getCode)
                .collect(Collectors.toCollection(TreeSet::new));
        systemLogService.saveSecurityAuditLog(null, null, "ASSIGN ACCESS ROLES",
                "Changed access roles for user " + target.getPublicId()
                        + "; before=" + before + "; after=" + after);
    }

    private Set<Permission> resolvePermissions(Set<String> codes) {
        List<Permission> found = permissionRepository.findAllById(codes);
        if (found.size() != codes.size()) {
            Set<String> known = found.stream().map(Permission::getCode).collect(Collectors.toSet());
            Set<String> unknown = new TreeSet<>(codes);
            unknown.removeAll(known);
            throw new IllegalArgumentException("Unknown permission codes: " + unknown);
        }
        return new LinkedHashSet<>(found);
    }

    private Set<AccessBundle> resolveBundles(Set<Long> ids, Set<UUID> publicIds) {
        Set<Long> requestedIds = ids == null ? Set.of() : ids;
        Set<UUID> requestedPublicIds = publicIds == null ? Set.of() : publicIds;
        if (requestedIds.isEmpty() && requestedPublicIds.isEmpty()) {
            throw new IllegalArgumentException("At least one bundle ID or public UUID is required.");
        }
        List<AccessBundle> foundById = accessBundleRepository.findAllById(requestedIds);
        List<AccessBundle> foundByPublicId = requestedPublicIds.isEmpty()
                ? List.of() : accessBundleRepository.findAllByPublicIdIn(requestedPublicIds);
        if (foundById.size() != requestedIds.size() || foundByPublicId.size() != requestedPublicIds.size()) {
            throw new ResourceNotFoundException("One or more access bundles were not found.");
        }
        Set<AccessBundle> result = new LinkedHashSet<>(foundById);
        result.addAll(foundByPublicId);
        if (result.size() != requestedIds.size() + requestedPublicIds.size()) {
            throw new IllegalArgumentException("Duplicate bundle references were supplied.");
        }
        return result;
    }

    private void requireNoAdministratorBundle(Set<AccessBundle> bundles) {
        if (bundles.stream().anyMatch(bundle -> ADMINISTRATOR_BUNDLE.equals(bundle.getCode()))) {
            throw new IllegalArgumentException(
                    "The full administrator bundle can only belong to the built-in administrator role.");
        }
    }


    private User currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            return null;
        }
        return userRepository.findWithAccessControlByUsername(authentication.getName())
                .orElse(null);
    }

    private void requireNotAssignedToCurrentActor(AccessRole role) {
        User actor = currentActor();
        if (actor != null && actor.getAccessRoles().stream()
                .anyMatch(assigned -> role.getId().equals(assigned.getId()))) {
            throw new IllegalArgumentException("Administrators cannot modify a role assigned to themselves.");
        }
    }

    private void requireBundleNotAssignedToCurrentActor(AccessBundle bundle) {
        User actor = currentActor();
        if (actor == null) {
            return;
        }
        boolean assignedToActor = actor.getAccessRoles().stream()
                .flatMap(role -> role.getBundles().stream())
                .anyMatch(assigned -> bundle.getId().equals(assigned.getId()));
        if (assignedToActor) {
            throw new IllegalArgumentException("Administrators cannot modify a bundle assigned to themselves.");
        }
    }

    private void requireCustom(boolean builtIn, String message) {
        if (builtIn) throw new IllegalArgumentException(message);
    }

    private void requireSameCode(String existing, String requested) {
        if (!existing.equals(requested)) {
            throw new IllegalArgumentException("Access role and bundle codes are immutable.");
        }
    }

    private Set<String> permissionCodes(Set<Permission> permissions) {
        return permissions.stream().map(Permission::getCode)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private Set<String> bundleCodes(Set<AccessBundle> bundles) {
        return bundles.stream().map(AccessBundle::getCode)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private AccessBundleResponse toBundleResponse(AccessBundle bundle) {
        return new AccessBundleResponse(
                bundle.getId(), bundle.getPublicId(), bundle.getCode(), bundle.getName(),
                bundle.getDescription(), bundle.isBuiltIn(),
                permissionCodes(bundle.getPermissions()));
    }

    private AccessRoleResponse toRoleResponse(AccessRole role) {
        Set<AccessBundle> bundles = role.getBundles();
        return new AccessRoleResponse(
                role.getId(), role.getPublicId(), role.getCode(), role.getName(), role.getDescription(),
                role.isBuiltIn(),
                bundles.stream().map(AccessBundle::getId).collect(Collectors.toCollection(TreeSet::new)),
                bundles.stream().map(AccessBundle::getPublicId).collect(Collectors.toCollection(TreeSet::new)),
                bundleCodes(bundles));
    }
}
