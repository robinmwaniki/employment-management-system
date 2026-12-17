package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies payroll read and mutation permissions across numeric and UUID routes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PayrollPermissionAuthorizationIntegrationTest {

    private static final String MISSING_NUMERIC_ID = Long.toString(Long.MAX_VALUE);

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
    void payrollReadPermissionProtectsNumericAndPublicUuidRoutes() throws Exception {
        User reader = createEmployeeUser("payroll-read-alias-reader@example.test",
                Set.of("payroll.read"));
        String token = bearer(tokenFor(reader.getUsername()));
        String publicId = UUID.randomUUID().toString();

        mockMvc.perform(get("/api/payroll/" + MISSING_NUMERIC_ID)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/payroll/public/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());

        User denied = createEmployeeUser("payroll-read-alias-denied@example.test", Set.of());
        String deniedToken = bearer(tokenFor(denied.getUsername()));
        mockMvc.perform(get("/api/payroll/" + MISSING_NUMERIC_ID)
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/payroll/public/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/payroll/" + MISSING_NUMERIC_ID))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payroll/public/" + publicId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void payrollManagePermissionProtectsNumericAndPublicUuidDeleteRoutes() throws Exception {
        User manager = createEmployeeUser("payroll-manage-alias-manager@example.test",
                Set.of("payroll.manage"));
        String managerToken = bearer(tokenFor(manager.getUsername()));
        String publicId = UUID.randomUUID().toString();

        // A missing resource proves the authorized request reached the service layer.
        mockMvc.perform(delete("/api/payroll/" + MISSING_NUMERIC_ID)
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/payroll/public/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNotFound());

        User reader = createEmployeeUser("payroll-manage-alias-reader@example.test",
                Set.of("payroll.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));
        mockMvc.perform(delete("/api/payroll/" + MISSING_NUMERIC_ID)
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/payroll/public/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/payroll/" + MISSING_NUMERIC_ID))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/payroll/public/" + publicId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void malformedPublicUuidIsRejectedBeforePayrollLookup() throws Exception {
        User reader = createEmployeeUser("payroll-malformed-uuid-reader@example.test",
                Set.of("payroll.read"));
        String token = bearer(tokenFor(reader.getUsername()));

        mockMvc.perform(get("/api/payroll/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest());
    }

    private User createEmployeeUser(String username, Set<String> permissionCodes) {
        AccessRole role = new AccessRole();
        role.setCode("TEST_" + username.replaceAll("[^A-Za-z0-9]", "_").toUpperCase());
        role.setName("Integration test access role");
        role.setDescription("Temporary role created inside a rolled-back test transaction.");
        role.setBuiltIn(false);

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("TEST_BUNDLE_" + username.replaceAll("[^A-Za-z0-9]", "_").toUpperCase());
        bundle.setName("Integration test access bundle");
        bundle.setDescription("Temporary bundle created inside a rolled-back test transaction.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet()));

        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);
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

    private String tokenFor(String username) {
        return jwtService.generateToken(userDetailsService.loadUserByUsername(username));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
