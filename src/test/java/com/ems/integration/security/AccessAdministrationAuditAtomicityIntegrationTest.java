package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.repository.AccessBundleRepository;
import com.ems.security.service.AccessAdministrationService;
import com.ems.service.interfaces.SystemLogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

/**
 * Ensures a privilege-changing access-control operation is rolled back when
 * its mandatory security audit record cannot be persisted.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessAdministrationAuditAtomicityIntegrationTest {

    @Autowired
    private AccessAdministrationService accessAdministrationService;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @MockitoBean
    private SystemLogService systemLogService;

    @Test
    void creatingAccessBundleRollsBackWhenSecurityAuditWriteFails() {
        String bundleCode = "TEST_AUDIT_ROLLBACK_" +
                UUID.randomUUID().toString().replace("-", "");
        AccessBundleRequest request = new AccessBundleRequest(
                bundleCode,
                "Audit rollback test",
                "Must not persist without its security audit record.",
                Set.of("employee.read"));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "audit-rollback-admin",
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_ADMIN"),
                                new SimpleGrantedAuthority("access.manage"))));
        try {
            doThrow(new IllegalStateException("Audit persistence unavailable"))
                    .when(systemLogService)
                    .saveSecurityAuditLog(any(), any(), eq("CREATE ACCESS BUNDLE"), anyString());

            assertThrows(IllegalStateException.class,
                    () -> accessAdministrationService.createBundle(request));

            // The service method owns the transaction. This assertion runs after
            // its proxy has rolled the transaction back.
            assertThat(accessBundleRepository.existsByCode(bundleCode)).isFalse();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
