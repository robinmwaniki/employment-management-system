package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.LeaveRequest;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.LeaveService;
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

/** Verifies leave permissions remain enforced when callers bypass the REST controllers. */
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
    void staffLeaveReadsRequireLeaveReadAndEmployeeListsRequireSelfRead() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> leaveService.getAllLeaves(0, 10));

        authenticate("staff-reader", "leave.read");
        assertThat(leaveService.getAllLeaves(0, 10)).isNotNull();
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.getLeaveByPublicId(UUID.randomUUID()));

        authenticate("employee-self-reader", "leave.self.read");
        assertThrows(AccessDeniedException.class, () -> leaveService.getAllLeaves(0, 10));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.getEmployeeLeaves(Long.MAX_VALUE, 0, 10));

        authenticate("staff-reader", "leave.read");
        assertThrows(AccessDeniedException.class,
                () -> leaveService.getEmployeeLeaves(Long.MAX_VALUE, 0, 10));
    }

    @Test
    void leaveApprovalAndStaffCancellationRequireTheirDistinctPermissions() {
        authenticate("leave-reader", "leave.read");
        assertThrows(AccessDeniedException.class, () -> leaveService.approveLeave(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class, () -> leaveService.rejectLeave(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class, () -> leaveService.cancelLeave(Long.MAX_VALUE));

        authenticate("leave-approver", "leave.approve");
        assertThrows(ResourceNotFoundException.class, () -> leaveService.approveLeave(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class, () -> leaveService.rejectLeave(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class, () -> leaveService.cancelLeave(Long.MAX_VALUE));

        authenticate("leave-manager", "leave.manage");
        assertThrows(ResourceNotFoundException.class, () -> leaveService.cancelLeave(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelLeaveByPublicId(UUID.randomUUID()));
    }

    @Test
    void employeeSelfCancellationAndLeaveApplicationRequireTheirDedicatedPermissions() {
        authenticate("leave-reader", "leave.read");
        assertThrows(AccessDeniedException.class,
                () -> leaveService.cancelOwnLeave(UUID.randomUUID(), Long.MAX_VALUE));

        authenticate("employee-canceller", "leave.self.cancel");
        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelOwnLeave(UUID.randomUUID(), Long.MAX_VALUE));

        authenticate("staff-applicant", "leave.create");
        assertThrows(IllegalArgumentException.class,
                () -> leaveService.applyLeave(new LeaveRequest()));

        authenticate("employee-applicant", "leave.self.create");
        assertThrows(IllegalArgumentException.class,
                () -> leaveService.applyLeave(new LeaveRequest()));
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
