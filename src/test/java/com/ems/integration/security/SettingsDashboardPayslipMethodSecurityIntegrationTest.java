package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.service.impl.CompanyProfileServiceImpl;
import com.ems.service.interfaces.DashboardService;
import com.ems.service.interfaces.PdfService;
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

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies settings, dashboard and payslip service methods enforce their permissions directly. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SettingsDashboardPayslipMethodSecurityIntegrationTest {

    @Autowired
    private CompanyProfileServiceImpl companyProfileService;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private PdfService pdfService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void companyProfileOperationsRequireSettingsManage() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> companyProfileService.getProfile());
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> companyProfileService.updateProfile(null));

        authenticate("settings-denied", "reports.read");
        assertThrows(AccessDeniedException.class, () -> companyProfileService.getProfile());
        assertThrows(AccessDeniedException.class, () -> companyProfileService.updateProfile(null));
    }

    @Test
    @Transactional
    void dashboardRequiresReportsRead() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> dashboardService.getDashboardStatistics());

        authenticate("dashboard-denied", "settings.manage");
        assertThrows(AccessDeniedException.class,
                () -> dashboardService.getDashboardStatistics());
    }

    @Test
    @Transactional
    void payslipGenerationRequiresPayrollRead() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> pdfService.generatePayslip(Long.MAX_VALUE));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> pdfService.generatePayslip(UUID.randomUUID()));

        authenticate("payslip-denied", "payroll.self.read");
        assertThrows(AccessDeniedException.class,
                () -> pdfService.generatePayslip(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> pdfService.generatePayslip(UUID.randomUUID()));

        authenticate("payslip-staff-only", "payroll.read");
        assertThrows(AccessDeniedException.class,
                () -> pdfService.generateEmployeePayslip(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> pdfService.generateEmployeePayslip(Long.MAX_VALUE, UUID.randomUUID()));
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
