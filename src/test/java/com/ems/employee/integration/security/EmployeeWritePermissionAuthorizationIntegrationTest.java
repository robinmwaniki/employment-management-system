package com.ems.employee.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.department.repository.DepartmentRepository;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies employee create/update/search operations enforce their domain
 * permissions and preserve numeric/public-UUID department request support.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EmployeeWritePermissionAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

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
    void employeeCreateRequiresEmployeeCreatePermission() throws Exception {
        String suffix = suffix();
        Department department = createDepartment();
        User creator = createUser("employee-create-" + suffix + "@example.test",
                Set.of("employee.create"));
        User reader = createUser("employee-create-reader-" + suffix + "@example.test",
                Set.of("employee.read"));
        String phoneSuffix = suffix.replaceAll("[A-F]", "0").substring(0, 8);
        String request = """
                {
                  "firstName": "Created",
                  "lastName": "Employee%s",
                  "email": "created-%s@example.test",
                  "phoneNumber": "+2547%s",
                  "salary": 35000.00,
                  "hireDate": "2025-01-15",
                  "departmentPublicId": "%s"
                }
                """.formatted(suffix, suffix, phoneSuffix, department.getPublicId());

        mockMvc.perform(post("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void employeeUpdateRequiresEmployeeUpdatePermissionOnNumericAndPublicUuidRoutes()
            throws Exception {
        String suffix = suffix();
        Department department = createDepartment();
        Employee numericEmployee = createEmployee("numeric-" + suffix, department);
        Employee publicEmployee = createEmployee("public-" + suffix, department);
        User updater = createUser("employee-updater-" + suffix + "@example.test",
                Set.of("employee.update"));
        User reader = createUser("employee-update-reader-" + suffix + "@example.test",
                Set.of("employee.read"));
        String numericRequest = employeeRequest("UpdatedNumeric" + suffix,
                "numeric-updated-" + suffix, department.getId(), null);
        String publicRequest = employeeRequest("UpdatedPublic" + suffix,
                "public-updated-" + suffix, null, department.getPublicId());

        mockMvc.perform(put("/api/employees/" + numericEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(updater))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(numericRequest))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/employees/public/" + publicEmployee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(updater))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicRequest))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/employees/" + numericEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(numericRequest))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/employees/public/" + publicEmployee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(reader))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/employees/" + numericEmployee.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(numericRequest))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/employees/public/" + publicEmployee.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicRequest))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void employeeSearchRequiresEmployeeReadPermission() throws Exception {
        String suffix = suffix();
        Department department = createDepartment();
        createEmployee("search-" + suffix, department);
        User reader = createUser("employee-search-reader-" + suffix + "@example.test",
                Set.of("employee.read"));
        User denied = createUser("employee-search-denied-" + suffix + "@example.test", Set.of());

        String route = "/api/employees/search?keyword=search-" + suffix;
        mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, bearerToken(reader)))
                .andExpect(status().isOk());
        mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, bearerToken(denied)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(route)).andExpect(status().isUnauthorized());
    }

    private String employeeRequest(String lastName, String emailPrefix,
                                   Long departmentId, UUID departmentPublicId) {
        String departmentField = departmentId != null
                ? "\"departmentId\": " + departmentId
                : "\"departmentPublicId\": \"" + departmentPublicId + "\"";
        String unique = suffix();
        String phoneSuffix = unique.replaceAll("[A-F]", "0").substring(0, 8);
        return """
                {
                  "firstName": "Updated",
                  "lastName": "%s",
                  "email": "%s-%s@example.test",
                  "phoneNumber": "+2547%s",
                  "salary": 42000.00,
                  "hireDate": "2025-02-01",
                  %s
                }
                """.formatted(lastName, emailPrefix, unique, phoneSuffix, departmentField);
    }

    private Department createDepartment() {
        String suffix = suffix();
        return departmentRepository.saveAndFlush(Department.builder()
                .name("Employee write test department " + suffix)
                .code("EW" + suffix)
                .build());
    }

    private Employee createEmployee(String suffix, Department department) {
        String unique = UUID.randomUUID().toString().replace("-", "");
        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Existing")
                .lastName("Employee " + suffix)
                .email("existing-" + unique + "@example.test")
                .phoneNumber("+2547" + unique.replaceAll("[a-f]", "0").substring(0, 8))
                .salary(new BigDecimal("30000.00"))
                .hireDate(LocalDate.of(2024, 1, 1))
                .department(department)
                .build());
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        Set<Permission> permissions = permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet());

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("EMPLOYEE_WRITE_BUNDLE_" + suffix);
        bundle.setName("Employee write test bundle");
        bundle.setDescription("Synthetic bundle for employee write authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("EMPLOYEE_WRITE_ROLE_" + suffix);
        role.setName("Employee write test role");
        role.setDescription("Synthetic role for employee write authorization tests.");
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
