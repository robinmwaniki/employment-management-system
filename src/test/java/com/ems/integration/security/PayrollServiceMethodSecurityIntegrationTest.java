package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.PayrollService;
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
 * Verifies payroll authorization at the application-service boundary.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PayrollServiceMethodSecurityIntegrationTest {

    @Autowired
    private PayrollService payrollService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void payrollServiceRejectsUnauthenticatedDirectCalls() {
        SecurityContextHolder.clearContext();

        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> payrollService.getAllPayrolls(0, 10));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> payrollService.generatePayroll(null));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));
    }

    @Test
    void readPermissionAllowsOnlyPayrollReads() {
        authenticate("payroll-reader", "payroll.read");

        assertThat(payrollService.getAllPayrolls(0, 10)).isNotNull();
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getPayroll(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayroll(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayroll(Long.MAX_VALUE, UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayrolls(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayrolls(UUID.randomUUID(), 0, 10));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getPayrollByPublicId(UUID.randomUUID()));

        assertThrows(AccessDeniedException.class,
                () -> payrollService.generatePayroll(null));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.updatePayroll(Long.MAX_VALUE, null));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.updatePayrollByPublicId(UUID.randomUUID(), null));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.deletePayrollByPublicId(UUID.randomUUID()));
    }

    @Test
    void generatePermissionDoesNotGrantReadOrManagement() {
        authenticate("payroll-generator", "payroll.generate");

        assertThrows(NullPointerException.class,
                () -> payrollService.generatePayroll(null));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.getAllPayrolls(0, 10));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.getPayroll(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.updatePayroll(Long.MAX_VALUE, null));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));
    }

    @Test
    void managePermissionDoesNotGrantPayrollReadOrGeneration() {
        authenticate("payroll-manager", "payroll.manage");

        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.deletePayrollByPublicId(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.updatePayroll(Long.MAX_VALUE, null));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.updatePayrollByPublicId(UUID.randomUUID(), null));

        assertThrows(AccessDeniedException.class,
                () -> payrollService.getAllPayrolls(0, 10));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.getPayroll(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.generatePayroll(null));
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
