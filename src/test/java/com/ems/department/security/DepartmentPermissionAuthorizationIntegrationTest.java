package com.ems.department.security;

import com.ems.TestcontainersConfiguration;
import com.ems.department.repository.DepartmentRepository;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Department;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies department read and delete permissions across numeric and UUID routes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DepartmentPermissionAuthorizationIntegrationTest {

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
    private DepartmentRepository departmentRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void departmentReadPermissionProtectsNumericAndPublicUuidLookups() throws Exception {
        Department department = createDepartment();
        User reader = createEmployeeUser("department-read-alias-reader@example.test",
                Set.of("department.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));

        mockMvc.perform(get("/api/departments")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/departments/" + department.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/departments/public/" + department.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());

        User denied = createEmployeeUser("department-read-alias-denied@example.test", Set.of());
        String deniedToken = bearer(tokenFor(denied.getUsername()));
        mockMvc.perform(get("/api/departments/" + department.getId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/departments/public/" + department.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/departments"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/departments/" + department.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/departments/public/" + department.getPublicId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void publicUuidLookupRejectsMalformedAndUnknownIdentifiers() throws Exception {
        User reader = createEmployeeUser("department-public-uuid-reader-"
                        + UUID.randomUUID() + "@example.test",
                Set.of("department.read"));
        String token = bearer(tokenFor(reader.getUsername()));

        mockMvc.perform(get("/api/departments/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/departments/public/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void departmentDeletePermissionProtectsNumericAndPublicUuidRoutes() throws Exception {
        Department numericDepartment = createDepartment();
        Department publicDepartment = createDepartment();
        Department protectedDepartment = createDepartment();

        User manager = createEmployeeUser("department-delete-alias-manager@example.test",
                Set.of("department.delete"));
        String managerToken = bearer(tokenFor(manager.getUsername()));

        mockMvc.perform(delete("/api/departments/" + numericDepartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/departments/public/" + publicDepartment.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNoContent());

        User reader = createEmployeeUser("department-delete-alias-reader@example.test",
                Set.of("department.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));
        mockMvc.perform(delete("/api/departments/" + protectedDepartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/departments/public/" + protectedDepartment.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/departments/" + protectedDepartment.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/departments/public/" + protectedDepartment.getPublicId()))
                .andExpect(status().isUnauthorized());
    }


    @Test
    @Transactional
    void departmentCreateRequiresDepartmentCreatePermission() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        User creator = createEmployeeUser("department-create-" + suffix + "@example.test",
                Set.of("department.create"));
        User reader = createEmployeeUser("department-create-reader-" + suffix + "@example.test",
                Set.of("department.read"));
        String request = """
                {
                  "name": "Created Department %s",
                  "code": "CD%s"
                }
                """.formatted(suffix, suffix);

        mockMvc.perform(post("/api/departments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(creator.getUsername())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/departments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(reader.getUsername())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void departmentUpdateRequiresDepartmentUpdatePermissionOnBothIdForms() throws Exception {
        Department numericDepartment = createDepartment();
        Department publicDepartment = createDepartment();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        User updater = createEmployeeUser("department-update-" + suffix + "@example.test",
                Set.of("department.update"));
        User reader = createEmployeeUser("department-update-reader-" + suffix + "@example.test",
                Set.of("department.read"));
        String numericRequest = """
                {"name":"Updated Numeric %s","code":"UN%s"}
                """.formatted(suffix, suffix);
        String publicRequest = """
                {"name":"Updated Public %s","code":"UP%s"}
                """.formatted(suffix, suffix);

        mockMvc.perform(put("/api/departments/" + numericDepartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(updater.getUsername())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(numericRequest))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/departments/public/" + publicDepartment.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(updater.getUsername())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicRequest))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/departments/" + numericDepartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(reader.getUsername())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(numericRequest))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/departments/public/" + publicDepartment.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(reader.getUsername())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/departments/" + numericDepartment.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(numericRequest))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/departments/public/" + publicDepartment.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicRequest))
                .andExpect(status().isUnauthorized());
    }

    private Department createDepartment() {
        String unique = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        return departmentRepository.saveAndFlush(Department.builder()
                .name("Authorization Department " + unique)
                .code("AD" + unique.toUpperCase())
                .build());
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
