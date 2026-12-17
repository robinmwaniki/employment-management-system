package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.dto.request.AccessRoleRequest;
import com.ems.entity.SystemLog;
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
 * Verifies custom access-role lifecycle mutations are durably audited.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessRoleAuditPersistenceIntegrationTest {

    @Autowired
    private AccessAdministrationService accessAdministrationService;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @Test
    void roleCreateUpdateAndDeletePersistActorTargetAndPermissionState() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "audit-role-admin",
                        "not-used",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
                        new SimpleGrantedAuthority("access.manage"))));
        try {
            String suffix = UUID.randomUUID().toString().replace("-", "");
            String firstBundleCode = "ROLE_AUDIT_BUNDLE_A_" + suffix;
            String secondBundleCode = "ROLE_AUDIT_BUNDLE_B_" + suffix;
            String roleCode = "ROLE_AUDIT_CUSTOM_" + suffix;

            var firstBundle = accessAdministrationService.createBundle(new AccessBundleRequest(
                    firstBundleCode,
                    "Role audit bundle A",
                    "Initial bundle for access-role audit coverage.",
                    Set.of("employee.read")));
            var secondBundle = accessAdministrationService.createBundle(new AccessBundleRequest(
                    secondBundleCode,
                    "Role audit bundle B",
                    "Replacement bundle for access-role audit coverage.",
                    Set.of("department.read")));

            var created = accessAdministrationService.createRole(new AccessRoleRequest(
                    roleCode,
                    "Role audit lifecycle",
                    "Custom role used to verify lifecycle audit persistence.",
                    Set.of(firstBundle.id())));

            accessAdministrationService.updateRole(created.publicId(), new AccessRoleRequest(
                    roleCode,
                    "Role audit lifecycle updated",
                    "Updated bundle assignment.",
                    Set.of(secondBundle.id())));

            accessAdministrationService.deleteRole(created.publicId());

            SystemLog createAudit = auditFor("CREATE ACCESS ROLE", roleCode);
            assertActor(createAudit);
            assertThat(createAudit.getDescription())
                    .contains(roleCode)
                    .contains(firstBundleCode);

            SystemLog updateAudit = auditFor("UPDATE ACCESS ROLE", roleCode);
            assertActor(updateAudit);
            assertThat(updateAudit.getDescription())
                    .contains("bundles before=[" + firstBundleCode + "]")
                    .contains("after=[" + secondBundleCode + "]");

            SystemLog deleteAudit = auditFor("DELETE ACCESS ROLE", roleCode);
            assertActor(deleteAudit);
            assertThat(deleteAudit.getDescription())
                    .contains(roleCode)
                    .contains(secondBundleCode);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private SystemLog auditFor(String action, String roleCode) {
        return systemLogRepository.findAll().stream()
                .filter(entry -> action.equals(entry.getAction()))
                .filter(entry -> entry.getDescription() != null
                        && entry.getDescription().contains(roleCode))
                .findFirst()
                .orElseThrow(() -> new AssertionError(action + " audit was not persisted"));
    }

    private void assertActor(SystemLog audit) {
        assertThat(audit.getUsername()).isEqualTo("audit-role-admin");
        assertThat(audit.getRole()).isEqualTo("ADMIN");
        assertThat(audit.getCreatedAt()).isNotNull();
    }
}
