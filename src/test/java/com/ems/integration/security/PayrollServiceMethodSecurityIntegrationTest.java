package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.PayrollRequest;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.PayrollService;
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

/** Verifies payroll authorization remains enforced when services are called without controllers. */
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
    void payrollReadsRequirePayrollReadAtServiceBoundary() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> payrollService.getAllPayrolls(0, 10));

        authenticate("payroll-reader", "payroll.read");
        assertThat(payrollService.getAllPayrolls(0, 10)).isNotNull();
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getPayroll(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getPayrollByPublicId(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayrolls(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayrolls(Long.MAX_VALUE, 0, 10));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayrolls(UUID.randomUUID(), 0, 10));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayroll(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayroll(Long.MAX_VALUE, UUID.randomUUID()));

        authenticate("unrelated-reader", "employee.read");
        assertThrows(AccessDeniedException.class,
                () -> payrollService.getAllPayrolls(0, 10));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.getPayrollByPublicId(UUID.randomUUID()));
    }

    @Test
    void payrollGenerationRequiresPayrollGeneratePermission() {
        PayrollRequest request = requestForMissingEmployee();
        authenticate("payroll-reader", "payroll.read");
        assertThrows(AccessDeniedException.class,
                () -> payrollService.generatePayroll(request));

        authenticate("payroll-generator", "payroll.generate");
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.generatePayroll(request));
    }

    @Test
    void payrollMutationsRequirePayrollManagePermission() {
        PayrollRequest request = requestForMissingEmployee();
        authenticate("payroll-reader", "payroll.read");
        assertThrows(AccessDeniedException.class,
                () -> payrollService.updatePayroll(Long.MAX_VALUE, request));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.updatePayrollByPublicId(UUID.randomUUID(), request));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> payrollService.deletePayrollByPublicId(UUID.randomUUID()));

        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));

        authenticate("payroll-manager", "payroll.manage");
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.updatePayroll(Long.MAX_VALUE, request));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.updatePayrollByPublicId(UUID.randomUUID(), request));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.deletePayroll(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.deletePayrollByPublicId(UUID.randomUUID()));
    }

    private PayrollRequest requestForMissingEmployee() {
        PayrollRequest request = new PayrollRequest();
        request.setEmployeeId(Long.MAX_VALUE);
        return request;
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
