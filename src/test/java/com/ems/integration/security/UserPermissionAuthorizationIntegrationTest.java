package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import java.math.BigDecimal;
import java.time.LocalDate;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies user directory and account-management permissions for public UUID
 * routes, complementing the legacy numeric-ID lifecycle integration coverage.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserPermissionAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void userReadPermissionProtectsDirectoryAndPublicUuidLookup() throws Exception {
        String suffix = suffix();
        User target = createTargetUser("user-read-target-" + suffix + "@example.test");
        User reader = createUser("user-read-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        User denied = createUser("user-read-denied-" + suffix + "@example.test", Set.of());

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/public/" + target.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(target.getPublicId().toString()));

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(denied)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/public/" + target.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(denied)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/public/" + target.getPublicId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void publicUuidLookupRejectsMalformedAndUnknownIdentifiers() throws Exception {
        User reader = createUser("user-public-uuid-validation-" + suffix() + "@example.test",
                Set.of("user.read"));
        String token = bearerToken(reader);

        mockMvc.perform(get("/api/users/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/users/public/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void userManagePermissionProtectsPublicUuidAccountMutations() throws Exception {
        String suffix = suffix();
        User manager = createUser("user-manage-manager-" + suffix + "@example.test",
                Set.of("user.manage"));
        User reader = createUser("user-manage-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        User target = createTargetUser("user-manage-target-" + suffix + "@example.test");
        User protectedTarget = createTargetUser(
                "user-manage-protected-" + suffix + "@example.test");
        Employee employee = createEmployee("user-update-" + suffix);

        String updateRequest = """
                {
                  "employeeId": %d,
                  "username": "user-updated-%s@example.test",
                  "password": "",
                  "role": "ROLE_EMPLOYEE"
                }
                """.formatted(employee.getId(), suffix);

        mockMvc.perform(put("/api/users/public/" + target.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user-updated-" + suffix + "@example.test"));

        mockMvc.perform(post("/api/users/public/" + target.getPublicId() + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(post("/api/users/public/" + target.getPublicId() + "/enable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));

        mockMvc.perform(delete("/api/users/public/" + target.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertFalse(
                userRepository.existsById(target.getId()));

        mockMvc.perform(put("/api/users/public/" + protectedTarget.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users/public/" + protectedTarget.getPublicId() + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users/public/" + protectedTarget.getPublicId() + "/enable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/public/" + protectedTarget.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/public/" + protectedTarget.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/public/" + protectedTarget.getPublicId() + "/disable"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/public/" + protectedTarget.getPublicId() + "/enable"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/users/public/" + protectedTarget.getPublicId()))
                .andExpect(status().isUnauthorized());
    }


    @Test
    @Transactional
    void userManagePermissionProtectsUserCreation() throws Exception {
        String suffix = suffix();
        User manager = createUser("user-create-manager-" + suffix + "@example.test",
                Set.of("user.manage"));
        User reader = createUser("user-create-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        Employee employee = createEmployee("user-create-" + suffix);
        String request = """
                {
                  "employeeId": %d,
                  "username": "user-created-%s@example.test",
                  "password": "Temporary-Integration-Password-123!",
                  "role": "ROLE_EMPLOYEE"
                }
                """.formatted(employee.getId(), suffix);

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void userManagePermissionProtectsLegacyNumericAccountMutationRoutes() throws Exception {
        String suffix = suffix();
        User manager = createUser("user-numeric-manager-" + suffix + "@example.test",
                Set.of("user.manage"));
        User reader = createUser("user-numeric-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        User target = createTargetUser("user-numeric-target-" + suffix + "@example.test");
        User protectedTarget = createTargetUser(
                "user-numeric-protected-" + suffix + "@example.test");
        Employee employee = createEmployee("user-numeric-" + suffix);
        String updateRequest = """
                {
                  "employeeId": %d,
                  "username": "user-numeric-updated-%s@example.test",
                  "password": "",
                  "role": "ROLE_EMPLOYEE"
                }
                """.formatted(employee.getId(), suffix);

        mockMvc.perform(put("/api/users/" + target.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/users/" + target.getId() + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        mockMvc.perform(post("/api/users/" + target.getId() + "/enable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));

        mockMvc.perform(put("/api/users/" + protectedTarget.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users/" + protectedTarget.getId() + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users/" + protectedTarget.getId() + "/enable")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/" + protectedTarget.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/" + protectedTarget.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/" + protectedTarget.getId() + "/disable"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/" + protectedTarget.getId() + "/enable"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/users/" + protectedTarget.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/users/" + target.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(manager)))
                .andExpect(status().isNoContent());
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("USER_TEST_BUNDLE_" + suffix);
        bundle.setName("User authorization test bundle");
        bundle.setDescription("Synthetic bundle for user authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("USER_TEST_ROLE_" + suffix);
        role.setName("User authorization test role");
        role.setDescription("Synthetic role for user authorization tests.");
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

    private User createTargetUser(String username) {
        return userRepository.saveAndFlush(User.builder()
                .username(username)
                .password("integration-test-password-not-used-for-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of())
                .build());
    }

    private Employee createEmployee(String suffix) {
        String unique = UUID.randomUUID().toString().replace("-", "");
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("User Permission Department " + unique.substring(0, 8))
                .code("UP" + unique.substring(0, 8).toUpperCase())
                .build());
        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("User")
                .lastName("Permission")
                .email("user-permission-" + unique + "@example.test")
                .phoneNumber("+2547" + unique.substring(0, 9))
                .salary(new BigDecimal("30000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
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
