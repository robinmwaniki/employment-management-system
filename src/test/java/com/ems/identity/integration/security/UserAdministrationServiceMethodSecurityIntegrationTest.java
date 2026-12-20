package com.ems.identity.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.UserRequest;
import com.ems.entity.Role;
import com.ems.exception.ResourceNotFoundException;
import com.ems.identity.service.UserAdministrationService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Ensures user administration permissions are enforced when services are
 * invoked directly, not only through UserController.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserAdministrationServiceMethodSecurityIntegrationTest {

    @Autowired
    private UserAdministrationService userService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void userDirectoryReadsRequireUserReadAtServiceBoundary() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> userService.getAllUsers(0, 20));

        authenticate("user-reader", "user.read");
        assertThat(userService.getAllUsers(0, 20)).isNotNull();

        authenticate("employee-reader", "employee.read");
        assertThrows(AccessDeniedException.class,
                () -> userService.getAllUsers(0, 20));
    }

    @Test
    @Transactional
    void accountMutationsRequireUserManageAtServiceBoundary() {
        UserRequest request = new UserRequest();
        request.setEmployeePublicId(UUID.randomUUID());
        request.setUsername("service-security-user-" + UUID.randomUUID());
        request.setPassword("synthetic-password");
        request.setRole(Role.ROLE_EMPLOYEE);

        authenticate("user-reader", "user.read");
        assertThrows(AccessDeniedException.class,
                () -> userService.createUser(request));

        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> userService.createUser(request));

        authenticate("user-manager", "user.manage");
        assertThrows(ResourceNotFoundException.class,
                () -> userService.createUser(request));
        assertThrows(ResourceNotFoundException.class,
                () -> userService.disableUser(Long.MAX_VALUE));
    }

    private void authenticate(String username, String permission) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
                                new SimpleGrantedAuthority(permission))));
    }
}
