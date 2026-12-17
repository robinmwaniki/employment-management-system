package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.entity.AccessBundle;
import com.ems.entity.SystemLog;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.SystemLogRepository;
import com.ems.security.service.AccessAdministrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies access-bundle audit records preserve the permission state on both
 * sides of a privilege change.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessAdministrationAuditStateIntegrationTest {

    @Autowired
    private AccessAdministrationService accessAdministrationService;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @Test
    @Transactional
    void updatingBundleAuditsPermissionStateBeforeAndAfter() {
        String code = "TEST_AUDIT_STATE_" + UUID.randomUUID().toString().replace("-", "");
        AccessBundle bundle = new AccessBundle();
        bundle.setCode(code);
        bundle.setName("Audit state integration test");
        bundle.setDescription("Verifies before and after permission snapshots.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permissionRepository.findById("employee.read").orElseThrow()));
        AccessBundle saved = accessBundleRepository.saveAndFlush(bundle);

        accessAdministrationService.updateBundle(saved.getPublicId(),
                new AccessBundleRequest(
                        code,
                        "Updated audit state integration test",
                        "Permission changed for audit verification.",
                        Set.of("reports.read")));

        SystemLog audit = systemLogRepository.findAll().stream()
                .filter(entry -> "UPDATE ACCESS BUNDLE".equals(entry.getAction()))
                .filter(entry -> entry.getDescription() != null
                        && entry.getDescription().contains(code))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Bundle update audit entry was not persisted"));

        assertThat(audit.getDescription())
                .contains("permissions before=[employee.read]")
                .contains("after=[reports.read]");
    }
}
