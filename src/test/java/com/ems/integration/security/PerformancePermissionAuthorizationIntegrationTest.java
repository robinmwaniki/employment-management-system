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
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies performance read/create/update/delete authorities across legacy
 * numeric routes and public-UUID aliases using PostgreSQL-backed bearer tokens.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PerformancePermissionAuthorizationIntegrationTest {

    private static final String MISSING_ID = Long.toString(Long.MAX_VALUE);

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
    void performanceReadPermissionProtectsCollectionAndNumericAndPublicUuidAliases()
            throws Exception {
        String suffix = suffix();
        String publicReviewId = UUID.randomUUID().toString();
        String publicEmployeeId = UUID.randomUUID().toString();
        User reader = createUser("performance-reader-" + suffix + "@example.test",
                Set.of("performance.read"));
        User denied = createUser("performance-denied-" + suffix + "@example.test", Set.of());
        String readerToken = bearerToken(reader);
        String deniedToken = bearerToken(denied);

        mockMvc.perform(get("/api/performance")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/performance/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/performance/public/" + publicReviewId)
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/performance/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/performance/employee/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/performance/employee/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/performance/employee/public/" + publicEmployeeId)
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/performance")
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/performance/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/performance/public/" + publicReviewId)
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/performance/employee/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/performance/employee/public/" + publicEmployeeId)
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/performance")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/performance/" + MISSING_ID)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/performance/public/" + publicReviewId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/performance/employee/" + MISSING_ID))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/performance/employee/public/" + publicEmployeeId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void performanceCreateRequiresPerformanceCreatePermission() throws Exception {
        String suffix = suffix();
        User creator = createUser("performance-creator-" + suffix + "@example.test",
                Set.of("performance.create"));
        User reader = createUser("performance-create-denied-" + suffix + "@example.test",
                Set.of("performance.read"));
        String request = """
                {
                  "employeeId": %d,
                  "reviewer": "Synthetic integration test"
                }
                """.formatted(Long.MAX_VALUE);

        mockMvc.perform(post("/api/performance")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/performance")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/performance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void performanceUpdateAndDeleteRequireTheirOwnPermissionsOnBothIdForms()
            throws Exception {
        String suffix = suffix();
        String publicReviewId = UUID.randomUUID().toString();
        User updater = createUser("performance-updater-" + suffix + "@example.test",
                Set.of("performance.update"));
        User deleter = createUser("performance-deleter-" + suffix + "@example.test",
                Set.of("performance.delete"));
        User reader = createUser("performance-mutation-reader-" + suffix + "@example.test",
                Set.of("performance.read"));
        String emptyUpdate = "{}";

        mockMvc.perform(put("/api/performance/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(updater))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyUpdate))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/performance/public/" + publicReviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(updater))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyUpdate))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/performance/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyUpdate))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/performance/public/" + publicReviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyUpdate))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/performance/" + MISSING_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyUpdate))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/performance/public/" + publicReviewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyUpdate))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/performance/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(deleter)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/performance/public/" + publicReviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(deleter)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/performance/" + MISSING_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/performance/public/" + publicReviewId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/performance/" + MISSING_ID))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/performance/public/" + publicReviewId))
                .andExpect(status().isUnauthorized());
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("PERFORMANCE_TEST_BUNDLE_" + suffix);
        bundle.setName("Performance authorization test bundle");
        bundle.setDescription("Synthetic bundle for performance authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("PERFORMANCE_TEST_ROLE_" + suffix);
        role.setName("Performance authorization test role");
        role.setDescription("Synthetic role for performance authorization tests.");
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
