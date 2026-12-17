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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies custom-role creation, updates and user assignments are durably
 * audited with the authenticated actor, target and before/after state.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccessRoleAssignmentAuditIntegrationTest {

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
    void creatingCustomRolePersistsActorAndAssignedBundleInAuditLog() throws Exception {
        String suffix = suffix();
        User actor = createUserWithPermission("role-create-actor-" + suffix + "@example.test",
                "ROLE_CREATE_ACTOR_" + suffix, "ROLE_CREATE_ACTOR_BUNDLE_" + suffix,
                "access.manage");
        AccessBundle bundle = createBundle("ROLE_CREATE_TARGET_BUNDLE_" + suffix, "employee.read");
        String roleCode = "ROLE_CREATE_CUSTOM_" + suffix;

        mockMvc.perform(post("/api/access/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "%s",
                                  "name": "Role creation audit test",
                                  "description": "Custom role created by integration test.",
                                  "bundleIds": [%d],
                                  "bundlePublicIds": []
                                }
                                """.formatted(roleCode, bundle.getId())))
                .andExpect(status().isCreated());

        SystemLog audit = findAudit("CREATE ACCESS ROLE", roleCode);
        assertAuditActor(audit, actor);
        assertThat(audit.getDescription()).contains(bundle.getCode());
    }

    @Test
    @Transactional
    void updatingCustomRolePersistsBundleStateBeforeAndAfter() throws Exception {
        String suffix = suffix();
        User actor = createUserWithPermission("role-update-actor-" + suffix + "@example.test",
                "ROLE_UPDATE_ACTOR_" + suffix, "ROLE_UPDATE_ACTOR_BUNDLE_" + suffix,
                "access.manage");
        AccessBundle previousBundle = createBundle("ROLE_UPDATE_BEFORE_" + suffix, "employee.read");
        AccessBundle replacementBundle = createBundle("ROLE_UPDATE_AFTER_" + suffix, "reports.read");
        String roleCode = "ROLE_UPDATE_CUSTOM_" + suffix;

        AccessRole role = new AccessRole();
        role.setCode(roleCode);
        role.setName("Role before update");
        role.setDescription("Original role state.");
        role.setBuiltIn(false);
        role.setBundles(Set.of(previousBundle));
        AccessRole savedRole = accessRoleRepository.saveAndFlush(role);

        mockMvc.perform(put("/api/access/roles/" + savedRole.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "%s",
                                  "name": "Role after update",
                                  "description": "Updated role state.",
                                  "bundleIds": [%d],
                                  "bundlePublicIds": []
                                }
                                """.formatted(roleCode, replacementBundle.getId())))
                .andExpect(status().isOk());

        SystemLog audit = findAudit("UPDATE ACCESS ROLE", roleCode);
        assertAuditActor(audit, actor);
        assertThat(audit.getDescription())
                .contains("before=" + Set.of(previousBundle.getCode()))
                .contains("after=" + Set.of(replacementBundle.getCode()));
    }

    @Test
    @Transactional
    void assigningCustomRolePersistsActorTargetAndBeforeAfterAssignments() throws Exception {
        String suffix = suffix();
        User actor = createUserWithPermission("role-assignment-actor-" + suffix + "@example.test",
                "ROLE_ASSIGN_ACTOR_" + suffix, "ROLE_ASSIGN_ACTOR_BUNDLE_" + suffix,
                "access.manage");
        User target = userRepository.saveAndFlush(User.builder()
                .username("role-assignment-target-" + suffix + "@example.test")
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of())
                .build());

        AccessBundle bundle = createBundle("ROLE_ASSIGN_TARGET_BUNDLE_" + suffix, "employee.read");
        String roleCode = "ROLE_ASSIGN_TARGET_" + suffix;
        AccessRole role = new AccessRole();
        role.setCode(roleCode);
        role.setName("Assignable custom role");
        role.setDescription("Role used by the assignment audit test.");
        role.setBuiltIn(false);
        role.setBundles(Set.of(bundle));
        AccessRole savedRole = accessRoleRepository.saveAndFlush(role);

        mockMvc.perform(put("/api/access/users/" + target.getPublicId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleIds": [],
                                  "rolePublicIds": ["%s"]
                                }
                                """.formatted(savedRole.getPublicId())))
                .andExpect(status().isNoContent());

        SystemLog audit = findAudit("ASSIGN ACCESS ROLES", target.getPublicId().toString());
        assertAuditActor(audit, actor);
        assertThat(audit.getDescription())
                .contains("before=[]")
                .contains("after=[" + roleCode + "]");

        User refreshedTarget = userRepository.findWithAccessControlByPublicId(target.getPublicId())
                .orElseThrow();
        assertThat(refreshedTarget.getAccessRoles())
                .extracting(AccessRole::getCode)
                .containsExactly(roleCode);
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
        bundle.setName("Integration test bundle");
        bundle.setDescription("Bundle used by access-control audit integration tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permission));
        return accessBundleRepository.saveAndFlush(bundle);
    }

    private String bearerToken(User user) {
        return "Bearer " + jwtService.generateToken(
                userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private SystemLog findAudit(String action, String marker) {
        return systemLogRepository.findAll().stream()
                .filter(entry -> action.equals(entry.getAction()))
                .filter(entry -> entry.getDescription() != null
                        && entry.getDescription().contains(marker))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Expected persisted " + action + " audit containing " + marker));
    }

    private void assertAuditActor(SystemLog audit, User actor) {
        assertThat(audit.getUsername()).isEqualTo(actor.getUsername());
        assertThat(audit.getRole()).isNotBlank();
        assertThat(audit.getCreatedAt()).isNotNull();
    }

    private String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
