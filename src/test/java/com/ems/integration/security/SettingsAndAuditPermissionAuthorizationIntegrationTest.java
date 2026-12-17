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
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies settings management and audit-log read permissions through the
 * real bearer-token filter and controller method-security boundary.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SettingsAndAuditPermissionAuthorizationIntegrationTest {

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
    void settingsManagePermissionProtectsCompanyProfileReadAndUpdate() throws Exception {
        String suffix = suffix();
        User manager = createUser("settings-manager-" + suffix + "@example.test",
                Set.of("settings.manage"));
        User reader = createUser("settings-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        String request = """
                {
                  "companyName": "EMS Settings Test %s",
                  "kraPin": "P000000001A",
                  "nssfEmployerNumber": "NSSF-TEST-%s",
                  "shaEmployerNumber": "SHA-TEST-%s",
                  "address": "Test address",
                  "phoneNumber": "+254700000000",
                  "email": "settings-test@example.test"
                }
                """.formatted(suffix, suffix, suffix);

        mockMvc.perform(get("/api/company-profile")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/company-profile")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("EMS Settings Test " + suffix));

        mockMvc.perform(get("/api/company-profile")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/company-profile")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/company-profile"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/company-profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void auditReadPermissionProtectsSystemLogDirectory() throws Exception {
        String suffix = suffix();
        User auditor = createUser("audit-reader-" + suffix + "@example.test",
                Set.of("audit.read"));
        User denied = createUser("audit-denied-" + suffix + "@example.test",
                Set.of("settings.manage"));

        mockMvc.perform(get("/api/system-logs")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(auditor)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/system-logs")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(denied)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/system-logs"))
                .andExpect(status().isUnauthorized());
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("SETTINGS_AUDIT_TEST_BUNDLE_" + suffix);
        bundle.setName("Settings and audit test bundle");
        bundle.setDescription("Synthetic bundle for settings and audit authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("SETTINGS_AUDIT_TEST_ROLE_" + suffix);
        role.setName("Settings and audit test role");
        role.setDescription("Synthetic role for settings and audit authorization tests.");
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

    private String bearerToken(User user) {
        return "Bearer " + jwtService.generateToken(
                userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
