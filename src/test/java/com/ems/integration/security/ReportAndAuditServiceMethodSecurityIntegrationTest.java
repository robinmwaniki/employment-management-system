package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.ReportService;
import com.ems.service.impl.StatutoryRemittanceReportService;
import java.time.YearMonth;
import com.ems.service.interfaces.SystemLogService;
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

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies report and audit reads are authorized even when services are called directly. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ReportAndAuditServiceMethodSecurityIntegrationTest {

    @Autowired
    private ReportService reportService;

    @Autowired
    private SystemLogService systemLogService;

    @Autowired
    private StatutoryRemittanceReportService statutoryRemittanceReportService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void everyReportRequiresReportsReadPermission() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> reportService.employeeReport());
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> statutoryRemittanceReportService.generate(YearMonth.of(2026, 10)));

        authenticate("report-reader", "reports.read");
        reportService.employeeReport();
        reportService.payrollReport();
        reportService.leaveReport();
        reportService.attendanceReport();
        reportService.performanceReport();
        assertThrows(ResourceNotFoundException.class,
                () -> statutoryRemittanceReportService.generate(YearMonth.of(2026, 10)));

        authenticate("report-denied", "audit.read");
        assertThrows(AccessDeniedException.class, () -> reportService.employeeReport());
        assertThrows(AccessDeniedException.class, () -> reportService.payrollReport());
        assertThrows(AccessDeniedException.class, () -> reportService.leaveReport());
        assertThrows(AccessDeniedException.class, () -> reportService.attendanceReport());
        assertThrows(AccessDeniedException.class, () -> reportService.performanceReport());
        assertThrows(AccessDeniedException.class,
                () -> statutoryRemittanceReportService.generate(YearMonth.of(2026, 10)));
    }

    @Test
    @Transactional
    void auditReadsRequireAuditReadPermission() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> systemLogService.getLogs(0, 10));

        authenticate("audit-reader", "audit.read");
        systemLogService.getLogs(0, 10);

        authenticate("audit-denied", "reports.read");
        assertThrows(AccessDeniedException.class,
                () -> systemLogService.getLogs(0, 10));
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
