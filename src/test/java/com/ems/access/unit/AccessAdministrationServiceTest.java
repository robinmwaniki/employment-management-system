package com.ems.access.unit;

import com.ems.access.service.AccessAdministrationService;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.dto.request.AccessRoleRequest;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.User;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.service.interfaces.SystemLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessAdministrationServiceTest {

    @Mock
    private PermissionRepository permissionRepository;

    @Mock
    private AccessBundleRepository accessBundleRepository;

    @Mock
    private AccessRoleRepository accessRoleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SystemLogService systemLogService;

    @InjectMocks
    private AccessAdministrationService service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsChangesToBuiltInBundles() {
        AccessBundle bundle = new AccessBundle();
        bundle.setCode("EMPLOYEE_SELF_SERVICE");
        bundle.setBuiltIn(true);
        when(accessBundleRepository.findWithPermissionsById(1L))
                .thenReturn(Optional.of(bundle));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateBundle(1L, new AccessBundleRequest(
                        "EMPLOYEE_SELF_SERVICE", "Changed", null, Set.of("employee.self.read"))));
    }

    @Test
    void rejectsChangesToBuiltInBundlesResolvedByPublicUuid() {
        UUID publicId = UUID.randomUUID();
        AccessBundle bundle = new AccessBundle();
        bundle.setCode("EMPLOYEE_SELF_SERVICE");
        bundle.setBuiltIn(true);
        when(accessBundleRepository.findWithPermissionsByPublicId(publicId))
                .thenReturn(Optional.of(bundle));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateBundle(publicId, new AccessBundleRequest(
                        "EMPLOYEE_SELF_SERVICE", "Changed", null, Set.of("employee.self.read"))));
    }

    @Test
    void rejectsChangesToBuiltInRolesResolvedByPublicUuid() {
        UUID publicId = UUID.randomUUID();
        AccessRole role = new AccessRole();
        role.setCode("ROLE_ADMIN");
        role.setBuiltIn(true);
        when(accessRoleRepository.findWithBundlesByPublicId(publicId))
                .thenReturn(Optional.of(role));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRole(publicId, new AccessRoleRequest(
                        "ROLE_ADMIN", "Changed", null, Set.of(1L))));
    }

    @Test
    void rejectsChangesToBuiltInRoles() {
        AccessRole role = new AccessRole();
        role.setCode("ROLE_ADMIN");
        role.setBuiltIn(true);
        when(accessRoleRepository.findWithBundlesById(1L))
                .thenReturn(Optional.of(role));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRole(1L, new AccessRoleRequest(
                        "ROLE_ADMIN", "Changed", null, Set.of(1L))));
    }

    @Test
    void preventsCustomRolesFromReceivingFullAdministratorBundle() {
        AccessBundle administratorBundle = new AccessBundle();
        administratorBundle.setCode("ADMINISTRATOR_FULL_ACCESS");
        administratorBundle.setBuiltIn(true);
        when(accessRoleRepository.existsByCode("CUSTOM_ADMIN"))
                .thenReturn(false);
        when(accessBundleRepository.findAllById(Set.of(1L)))
                .thenReturn(List.of(administratorBundle));

        assertThrows(IllegalArgumentException.class,
                () -> service.createRole(new AccessRoleRequest(
                        "CUSTOM_ADMIN", "Custom administrator", null, Set.of(1L))));
    }

    @Test
    void preventsAdministratorsFromChangingTheirOwnAccessAssignments() {
        UUID publicId = UUID.randomUUID();
        User target = User.builder()
                .username("admin@example.test")
                .build();
        when(userRepository.findWithAccessControlByPublicId(publicId))
                .thenReturn(Optional.of(target));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "admin@example.test",
                        "not-used",
                        List.of(new SimpleGrantedAuthority("access.manage"))));

        assertThrows(IllegalArgumentException.class,
                () -> service.assignCustomRoles(publicId, Set.of(7L)));
    }

    @Test
    void preventsAdministratorsFromEditingARoleAssignedToThemselves() {
        AccessRole role = new AccessRole();
        role.setId(9L);
        role.setCode("CUSTOM_ROLE");
        role.setBuiltIn(false);
        role.setBundles(Set.of());
        when(accessRoleRepository.findWithBundlesById(9L)).thenReturn(Optional.of(role));
        User actor = User.builder()
                .username("admin@example.test")
                .accessRoles(Set.of(role))
                .build();
        when(userRepository.findWithAccessControlByUsername("admin@example.test"))
                .thenReturn(Optional.of(actor));
        authenticateAsAdmin();

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRole(9L, new AccessRoleRequest(
                        "CUSTOM_ROLE", "Updated", null, Set.of(1L))));
    }

    @Test
    void preventsAdministratorsFromEditingABundleAssignedToTheirOwnRole() {
        AccessBundle bundle = new AccessBundle();
        bundle.setId(4L);
        bundle.setCode("CUSTOM_BUNDLE");
        bundle.setBuiltIn(false);
        AccessRole role = new AccessRole();
        role.setId(9L);
        role.setCode("CUSTOM_ROLE");
        role.setBuiltIn(false);
        role.setBundles(Set.of(bundle));
        when(accessBundleRepository.findWithPermissionsById(4L))
                .thenReturn(Optional.of(bundle));
        User actor = User.builder()
                .username("admin@example.test")
                .accessRoles(Set.of(role))
                .build();
        when(userRepository.findWithAccessControlByUsername("admin@example.test"))
                .thenReturn(Optional.of(actor));
        authenticateAsAdmin();

        assertThrows(IllegalArgumentException.class,
                () -> service.updateBundle(4L, new AccessBundleRequest(
                        "CUSTOM_BUNDLE", "Updated", null, Set.of("employee.read"))));
    }

    @Test
    void rejectsDeletionOfBuiltInBundle() {
        AccessBundle bundle = new AccessBundle();
        bundle.setCode("EMPLOYEE_SELF_SERVICE");
        bundle.setBuiltIn(true);
        when(accessBundleRepository.findWithPermissionsById(5L))
                .thenReturn(Optional.of(bundle));

        assertThrows(IllegalArgumentException.class, () -> service.deleteBundle(5L));
    }

    @Test
    void rejectsDeletionOfBundleStillAssignedToARole() {
        AccessBundle bundle = new AccessBundle();
        bundle.setId(5L);
        bundle.setCode("CUSTOM_BUNDLE");
        bundle.setBuiltIn(false);
        when(accessBundleRepository.findWithPermissionsById(5L))
                .thenReturn(Optional.of(bundle));
        when(accessRoleRepository.isBundleAssignedToRole(5L)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.deleteBundle(5L));
    }

    @Test
    void rejectsDeletionOfRoleStillAssignedToAUser() {
        AccessRole role = new AccessRole();
        role.setId(8L);
        role.setCode("CUSTOM_ROLE");
        role.setBuiltIn(false);
        role.setBundles(Set.of());
        when(accessRoleRepository.findWithBundlesById(8L))
                .thenReturn(Optional.of(role));
        when(userRepository.isAccessRoleAssignedToUser(8L)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.deleteRole(8L));
    }

    @Test
    void rejectsUnknownUserWhenReadingRoleAssignments() {
        UUID publicId = UUID.randomUUID();
        when(userRepository.findWithAccessControlByPublicId(publicId))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.getUserRoles(publicId));
    }

    @Test
    void rejectsUnknownUserForRoleAssignment() {
        UUID publicId = UUID.randomUUID();
        when(userRepository.findWithAccessControlByPublicId(publicId))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.assignCustomRoles(publicId, Set.of()));
    }

    private void authenticateAsAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "admin@example.test",
                        "not-used",
                        List.of(new SimpleGrantedAuthority("access.manage"))));
    }
}
