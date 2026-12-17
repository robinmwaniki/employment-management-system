package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies custom-role assignment is authorized and durably audited with the
 * authenticated actor, target user, and resulting assignment state.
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
    void assigningCustomRolePersistsActorTargetAndBeforeAfterAuditState() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        User actor = createUserWithPermission("access-audit-actor-" + suffix + "@example.test",
                "ACTOR_ROLE_" + suffix, "ACTOR_BUNDLE_" + suffix, "access.manage");
        User target = userRepository.saveAndFlush(User.builder()
                .username("access-audit-target-" + suffix + "@example.test")
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of())
                .build());

        AccessBundle targetBundle = new AccessBundle();
        targetBundle.setCode("TARGET_BUNDLE_" + suffix);
        targetBundle.setName("Target role bundle");
        targetBundle.setDescription("Bundle used by the assignment audit integration test.");
        targetBundle.setBuiltIn(false);
        targetBundle.setPermissions(Set.of(permissionRepository.findById("employee.read").orElseThrow()));
        AccessBundle savedTargetBundle = accessBundleRepository.saveAndFlush(targetBundle);

        AccessRole targetRole = new AccessRole();
        targetRole.setCode("TARGET_ROLE_" + suffix);
        targetRole.setName("Target custom role");
        targetRole.setDescription("Role assigned by the integration test.");
        targetRole.setBuiltIn(false);
        targetRole.setBundles(Set.of(savedTargetBundle));
        AccessRole savedTargetRole = accessRoleRepository.saveAndFlush(targetRole);

        String token = jwtService.generateToken(userDetailsService.loadUserByUsername(actor.getUsername()));
        String request = """
                {
                  "roleIds": [],
                  "rolePublicIds": ["%s"]
                }
                """.formatted(savedTargetRole.getPublicId());

        mockMvc.perform(put("/api/access/users/" + target.getPublicId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNoContent());

        SystemLog audit = systemLogRepository.findAll().stream()
                .filter(entry -> "ASSIGN ACCESS ROLES".equals(entry.getAction()))
                .filter(entry -> entry.getDescription() != null
                        && entry.getDescription().contains(target.getPublicId().toString()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Role assignment audit entry was not persisted"));

        assertThat(audit.getUsername()).isEqualTo(actor.getUsername());
        assertThat(audit.getRole()).isNotBlank();
        assertThat(audit.getCreatedAt()).isNotNull();
        assertThat(audit.getDescription())
                .contains("before=[]")
                .contains("after=[" + savedTargetRole.getCode() + "]");
    }

    private User createUserWithPermission(String username, String roleCode,
                                          String bundleCode, String permissionCode) {
        AccessBundle bundle = new AccessBundle();
        bundle.setCode(bundleCode);
        bundle.setName("Access audit actor bundle");
        bundle.setDescription("Grants access-management permission to the test actor.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permissionRepository.findById(permissionCode).orElseThrow()));
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode(roleCode);
        role.setName("Access audit actor role");
        role.setDescription("Assigned to the test actor.");
        role.setBuiltIn(false);
        role.setBundles(Set.of(savedBundle));
        AccessRole savedRole = accessRoleRepository.saveAndFlush(role);

        return userRepository.saveAndFlush(User.builder()
                .username(username)
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(savedRole))
                .build());
    }
}
