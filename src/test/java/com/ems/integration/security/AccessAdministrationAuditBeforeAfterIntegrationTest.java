package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.entity.SystemLog;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.SystemLogRepository;
import com.ems.security.service.AccessAdministrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies access-control audit records retain both sides of a permission change.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessAdministrationAuditBeforeAfterIntegrationTest {

    @Autowired
    private AccessAdministrationService accessAdministrationService;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @Test
    void updatingAccessBundlePersistsPreviousAndNewPermissionSetsInAudit() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "audit-test-admin",
                        "not-used",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
                        new SimpleGrantedAuthority("access.manage"))));
        try {
            String suffix = UUID.randomUUID().toString().replace("-", "");
            String bundleCode = "TEST_AUDIT_CHANGE_" + suffix;

            var created = accessAdministrationService.createBundle(new AccessBundleRequest(
                    bundleCode,
                    "Audit before after test",
                    "Verifies permission changes are fully auditable.",
                    Set.of("employee.read")));

            accessAdministrationService.updateBundle(created.publicId(), new AccessBundleRequest(
                    bundleCode,
                    "Audit before after test",
                    "Verifies permission changes are fully auditable.",
                    Set.of("department.read")));

            var persistedBundle = accessBundleRepository
                    .findWithPermissionsByPublicId(created.publicId())
                    .orElseThrow(() -> new AssertionError("Updated access bundle was not persisted"));
            assertThat(persistedBundle.getPermissions())
                    .extracting("code")
                    .containsExactly("department.read");

            SystemLog audit = systemLogRepository.findAll().stream()
                    .filter(entry -> "UPDATE ACCESS BUNDLE".equals(entry.getAction()))
                    .filter(entry -> entry.getDescription().contains(bundleCode))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Access bundle update audit was not persisted"));

            assertThat(audit.getDescription())
                    .contains("permissions before=[employee.read]")
                    .contains("after=[department.read]");
            assertThat(audit.getUsername()).isEqualTo("audit-test-admin");
            assertThat(audit.getRole()).isEqualTo("ADMIN");
            assertThat(audit.getCreatedAt()).isNotNull();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void deletingUnassignedAccessBundlePersistsActorAndPermissionSnapshot() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "audit-delete-admin",
                        "not-used",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
                                new SimpleGrantedAuthority("access.manage"))));
        try {
            String suffix = UUID.randomUUID().toString().replace("-", "");
            String bundleCode = "TEST_AUDIT_DELETE_" + suffix;

            var created = accessAdministrationService.createBundle(new AccessBundleRequest(
                    bundleCode,
                    "Audit delete test",
                    "Verifies bundle deletion retains its permission snapshot.",
                    Set.of("employee.read", "department.read")));

            accessAdministrationService.deleteBundle(created.publicId());

            assertThat(accessBundleRepository.findWithPermissionsByPublicId(created.publicId()))
                    .isEmpty();

            SystemLog audit = systemLogRepository.findAll().stream()
                    .filter(entry -> "DELETE ACCESS BUNDLE".equals(entry.getAction()))
                    .filter(entry -> entry.getDescription() != null
                            && entry.getDescription().contains(bundleCode))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Access bundle deletion audit was not persisted"));

            assertThat(audit.getDescription())
                    .contains(bundleCode)
                    .contains("permissions=[department.read, employee.read]");
            assertThat(audit.getUsername()).isEqualTo("audit-delete-admin");
            assertThat(audit.getRole()).isEqualTo("ADMIN");
            assertThat(audit.getCreatedAt()).isNotNull();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
