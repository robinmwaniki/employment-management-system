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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies every report endpoint enforces the same least-privilege reports.read grant.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ReportsPermissionAuthorizationIntegrationTest {

    private static final String[] REPORT_ROUTES = {
            "/api/dashboard",
            "/api/reports/employees",
            "/api/reports/payroll",
            "/api/reports/leave",
            "/api/reports/attendance",
            "/api/reports/performance",
            "/api/reports/statutory-remittances?month=2026-12",
            "/api/reports/statutory-remittances.csv?month=2026-12"
    };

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
    void reportsReadPermissionProtectsEveryReportEndpoint() throws Exception {
        String suffix = suffix();
        User reader = createUser("reports-reader-" + suffix + "@example.test",
                Set.of("reports.read"));
        User denied = createUser("reports-denied-" + suffix + "@example.test",
                Set.of("employee.read"));
        String readerToken = bearerToken(reader);
        String deniedToken = bearerToken(denied);

        for (String route : REPORT_ROUTES) {
            mockMvc.perform(get(route)
                            .header(HttpHeaders.AUTHORIZATION, readerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get(route)
                            .header(HttpHeaders.AUTHORIZATION, deniedToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get(route))
                    .andExpect(status().isUnauthorized());
        }
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("REPORTS_TEST_BUNDLE_" + suffix);
        bundle.setName("Reports authorization test bundle");
        bundle.setDescription("Synthetic bundle for reports authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("REPORTS_TEST_ROLE_" + suffix);
        role.setName("Reports authorization test role");
        role.setDescription("Synthetic role for reports authorization tests.");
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
