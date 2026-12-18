package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.LeaveService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies leave permissions are enforced when application services are called directly.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LeaveServiceMethodSecurityIntegrationTest {

    @Autowired
    private LeaveService leaveService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void leaveServiceRejectsUnauthenticatedDirectCalls() {
        SecurityContextHolder.clearContext();

        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> leaveService.getAllLeaves(0, 10));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> leaveService.applyLeave(null));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> leaveService.cancelOwnLeave(Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test
    void administrativeReadPermissionDoesNotGrantLeaveMutationsOrSelfService() {
        authenticate("leave-reader", "leave.read");

        assertThat(leaveService.getAllLeaves(0, 10)).isNotNull();
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.getLeaveById(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.getLeaveByPublicId(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.getEmployeeLeavesByPublicId(UUID.randomUUID(), 0, 10));

        assertThrows(AccessDeniedException.class,
                () -> leaveService.approveLeave(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.rejectLeaveByPublicId(UUID.randomUUID()));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.cancelLeave(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.cancelOwnLeave(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.getEmployeeLeaves(Long.MAX_VALUE, 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.applyLeave(null));
    }

    @Test
    void leaveApprovalAndManagementPermissionsRemainSeparate() {
        authenticate("leave-approver", "leave.approve");

        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.approveLeave(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.rejectLeaveByPublicId(UUID.randomUUID()));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.cancelLeaveByPublicId(UUID.randomUUID()));

        authenticate("leave-manager", "leave.manage");
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelLeave(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelLeaveByPublicId(UUID.randomUUID()));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.approveLeave(Long.MAX_VALUE));
    }

    @Test
    void selfServicePermissionsAreIndependentFromAdministrativePermissions() {
        authenticate("leave-self-reader", "leave.self.read");

        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.getEmployeeLeaves(Long.MAX_VALUE, 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.getAllLeaves(0, 10));

        authenticate("leave-self-creator", "leave.self.create");
        assertThrows(ResourceNotFoundException.class, () -> leaveService.applyLeave(null));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.getAllLeaves(0, 10));

        authenticate("leave-creator", "leave.create");
        assertThrows(NullPointerException.class, () -> leaveService.applyLeave(null));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.cancelOwnLeave(Long.MAX_VALUE, Long.MAX_VALUE));

        authenticate("leave-self-canceller", "leave.self.cancel");
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelOwnLeave(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelOwnLeave(UUID.randomUUID(), Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> leaveService.cancelLeave(Long.MAX_VALUE));
    }

    private void authenticate(String username, String permission) {
        SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
                                new SimpleGrantedAuthority(permission))));
    }
}
