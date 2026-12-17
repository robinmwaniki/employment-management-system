package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards against administrators changing their own effective permissions
 * through role assignment, role mutation or bundle mutation endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccessControlSelfElevationIntegrationTest {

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
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void administratorCannotAssignRolesOrModifyRolesAndBundlesAssignedToSelf() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        AccessBundle actorBundle = createBundle("SELF_GUARD_ACTOR_BUNDLE_" + suffix, "access.manage");
        AccessRole actorRole = createRole("SELF_GUARD_ACTOR_ROLE_" + suffix, actorBundle);
        User actor = userRepository.saveAndFlush(User.builder()
                .username("self-elevation-actor-" + suffix + "@example.test")
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(actorRole))
                .build());

        AccessBundle additionalBundle = createBundle(
                "SELF_GUARD_ADDITIONAL_BUNDLE_" + suffix, "employee.read");
        AccessRole additionalRole = createRole(
                "SELF_GUARD_ADDITIONAL_ROLE_" + suffix, additionalBundle);
        String token = "Bearer " + jwtService.generateToken(
                userDetailsService.loadUserByUsername(actor.getUsername()));

        mockMvc.perform(put("/api/access/users/" + actor.getPublicId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleIds": [%d],
                                  "rolePublicIds": []
                                }
                                """.formatted(additionalRole.getId())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/access/roles/" + actorRole.getId())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "%s",
                                  "name": "Attempted self role escalation",
                                  "description": "This update must be rejected.",
                                  "bundleIds": [%d],
                                  "bundlePublicIds": []
                                }
                                """.formatted(actorRole.getCode(), actorBundle.getId())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/access/bundles/" + actorBundle.getId())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "%s",
                                  "name": "Attempted self bundle escalation",
                                  "description": "This update must be rejected.",
                                  "permissionCodes": ["employee.read"]
                                }
                                """.formatted(actorBundle.getCode())))
                .andExpect(status().isBadRequest());
    }

    private AccessBundle createBundle(String code, String permissionCode) {
        Permission permission = permissionRepository.findById(permissionCode).orElseThrow();
        AccessBundle bundle = new AccessBundle();
        bundle.setCode(code);
        bundle.setName("Self-elevation test bundle");
        bundle.setDescription("Temporary bundle for self-elevation regression tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permission));
        return accessBundleRepository.saveAndFlush(bundle);
    }

    private AccessRole createRole(String code, AccessBundle bundle) {
        AccessRole role = new AccessRole();
        role.setCode(code);
        role.setName("Self-elevation test role");
        role.setDescription("Temporary role for self-elevation regression tests.");
        role.setBuiltIn(false);
        role.setBundles(Set.of(bundle));
        return accessRoleRepository.saveAndFlush(role);
    }
}
