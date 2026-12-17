package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.entity.SystemLog;
import com.ems.repository.SystemLogRepository;
import com.ems.security.service.AccessAdministrationService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies access-bundle deletion retains an actor, target and the permissions
 * that were removed in the durable security audit record.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessBundleDeleteAuditIntegrationTest {

    @Autowired
    private AccessAdministrationService accessAdministrationService;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void deletingCustomBundlePersistsActorTargetAndRemovedPermissions() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "audit-bundle-admin",
                        "not-used",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
                        new SimpleGrantedAuthority("access.manage"))));

        String suffix = UUID.randomUUID().toString().replace("-", "");
        String bundleCode = "BUNDLE_DELETE_AUDIT_" + suffix;
        var created = accessAdministrationService.createBundle(new AccessBundleRequest(
                bundleCode,
                "Bundle deletion audit",
                "Custom bundle used to verify deletion audit persistence.",
                Set.of("employee.read", "department.read")));

        accessAdministrationService.deleteBundle(created.publicId());

        SystemLog audit = systemLogRepository.findAll().stream()
                .filter(entry -> "DELETE ACCESS BUNDLE".equals(entry.getAction()))
                .filter(entry -> entry.getDescription() != null
                        && entry.getDescription().contains(bundleCode))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Bundle deletion audit was not persisted"));

        assertThat(audit.getUsername()).isEqualTo("audit-bundle-admin");
        assertThat(audit.getRole()).isEqualTo("ADMIN");
        assertThat(audit.getCreatedAt()).isNotNull();
        assertThat(audit.getDescription())
                .contains(bundleCode)
                .contains("employee.read")
                .contains("department.read");
    }
}
