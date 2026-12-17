package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.SystemLog;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.SystemLogRepository;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies removing a user's final custom role is audited with the prior and
 * resulting assignment state and immediately removes its effective permission.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccessRoleRevocationAuditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void revokingCustomRolesPersistsBeforeAndAfterAssignmentAudit() throws Exception {
        String suffix = suffix();
        User actor = createUserWithPermission("role-revoke-actor-" + suffix + "@example.test",
                "ROLE_REVOKE_ACTOR_" + suffix, "ROLE_REVOKE_ACTOR_BUNDLE_" + suffix,
                "access.manage");
        AccessBundle targetBundle = createBundle(
                "ROLE_REVOKE_TARGET_BUNDLE_" + suffix, "employee.read");
        String targetRoleCode = "ROLE_REVOKE_TARGET_" + suffix;
        AccessRole targetRole = new AccessRole();
        targetRole.setCode(targetRoleCode);
        targetRole.setName("Revocable custom role");
        targetRole.setDescription("Custom role used by assignment revocation audit test.");
        targetRole.setBuiltIn(false);
        targetRole.setBundles(Set.of(targetBundle));
        AccessRole savedTargetRole = accessRoleRepository.saveAndFlush(targetRole);

        User target = userRepository.saveAndFlush(User.builder()
                .username("role-revoke-target-" + suffix + "@example.test")
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(savedTargetRole))
                .build());

        mockMvc.perform(put("/api/access/users/" + target.getPublicId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleIds": [],
                                  "rolePublicIds": []
                                }
                                """))
                .andExpect(status().isNoContent());

        SystemLog audit = systemLogRepository.findAll().stream()
                .filter(entry -> "ASSIGN ACCESS ROLES".equals(entry.getAction()))
                .filter(entry -> entry.getDescription() != null
                        && entry.getDescription().contains(target.getPublicId().toString()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Role revocation audit was not persisted"));

        assertThat(audit.getUsername()).isEqualTo(actor.getUsername());
        assertThat(audit.getRole()).isNotBlank();
        assertNotNull(audit.getCreatedAt());
        assertThat(audit.getDescription())
                .contains("before=[" + targetRoleCode + "]")
                .contains("after=[]");

        User refreshedTarget = userRepository.findWithAccessControlByPublicId(target.getPublicId())
                .orElseThrow();
        assertThat(refreshedTarget.getAccessRoles()).isEmpty();
    }

    private User createUserWithPermission(String username, String roleCode,
                                          String bundleCode, String permissionCode) {
        AccessBundle bundle = createBundle(bundleCode, permissionCode);
        AccessRole role = new AccessRole();
        role.setCode(roleCode);
        role.setName("Access audit actor role");
        role.setDescription("Assigned to the test actor.");
        role.setBuiltIn(false);
        role.setBundles(Set.of(bundle));
        AccessRole savedRole = accessRoleRepository.saveAndFlush(role);

        return userRepository.saveAndFlush(User.builder()
                .username(username)
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(savedRole))
                .build());
    }

    private AccessBundle createBundle(String code, String permissionCode) {
        Permission permission = permissionRepository.findById(permissionCode).orElseThrow();
        AccessBundle bundle = new AccessBundle();
        bundle.setCode(code);
        bundle.setName("Role revocation test bundle");
        bundle.setDescription("Synthetic bundle for role revocation audit test.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permission));
        return accessBundleRepository.saveAndFlush(bundle);
    }

    private String bearerToken(User user) {
        return "Bearer " + jwtService.generateToken(
                userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
