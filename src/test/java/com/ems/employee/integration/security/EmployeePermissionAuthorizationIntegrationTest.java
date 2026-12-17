package com.ems.employee.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.department.repository.DepartmentRepository;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Department;
import com.ems.entity.Employee;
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
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies employee resource lookup and deletion permissions across both ID forms.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EmployeePermissionAuthorizationIntegrationTest {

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
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void employeeReadPermissionProtectsNumericAndPublicUuidLookups() throws Exception {
        Employee employee = createEmployee("read");
        User reader = createEmployeeUser("employee-read-alias-reader@example.test",
                Set.of("employee.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));

        mockMvc.perform(get("/api/employees/" + employee.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/employees/public/" + employee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());

        User denied = createEmployeeUser("employee-read-alias-denied@example.test", Set.of());
        String deniedToken = bearer(tokenFor(denied.getUsername()));
        mockMvc.perform(get("/api/employees/" + employee.getId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/employees/public/" + employee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/employees/" + employee.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/employees/public/" + employee.getPublicId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void employeeDeletePermissionProtectsNumericAndPublicUuidRoutes() throws Exception {
        Employee numericEmployee = createEmployee("delete-numeric");
        Employee publicEmployee = createEmployee("delete-public");
        Employee protectedEmployee = createEmployee("delete-protected");

        User manager = createEmployeeUser("employee-delete-alias-manager@example.test",
                Set.of("employee.delete"));
        String managerToken = bearer(tokenFor(manager.getUsername()));

        mockMvc.perform(delete("/api/employees/" + numericEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/employees/public/" + publicEmployee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken))
                .andExpect(status().isNoContent());

        User reader = createEmployeeUser("employee-delete-alias-reader@example.test",
                Set.of("employee.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));
        mockMvc.perform(delete("/api/employees/" + protectedEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/employees/public/" + protectedEmployee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/employees/" + protectedEmployee.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/employees/public/" + protectedEmployee.getPublicId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void employeeUpdatePermissionProtectsNumericAndPublicUuidRoutes() throws Exception {
        Employee numericEmployee = createEmployee("update-numeric");
        Employee publicEmployee = createEmployee("update-public");

        User manager = createEmployeeUser("employee-update-alias-manager@example.test",
                Set.of("employee.update"));
        String managerToken = bearer(tokenFor(manager.getUsername()));
        String numericPayload = employeeUpdatePayload(numericEmployee, "Updated Numeric");
        String publicPayload = employeeUpdatePayload(publicEmployee, "Updated Public");

        mockMvc.perform(put("/api/employees/" + numericEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken)
                        .contentType("application/json")
                        .content(numericPayload))
                .andDo(print())
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/employees/public/" + publicEmployee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken)
                        .contentType("application/json")
                        .content(publicPayload))
                .andExpect(status().isOk());

        User reader = createEmployeeUser("employee-update-alias-reader@example.test",
                Set.of("employee.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));
        mockMvc.perform(put("/api/employees/" + numericEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken)
                        .contentType("application/json")
                        .content(numericPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/employees/public/" + publicEmployee.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken)
                        .contentType("application/json")
                        .content(publicPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/employees/" + numericEmployee.getId())
                        .contentType("application/json")
                        .content(numericPayload))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/employees/public/" + publicEmployee.getPublicId())
                        .contentType("application/json")
                        .content(publicPayload))
                .andExpect(status().isUnauthorized());
    }

    private String employeeUpdatePayload(Employee employee, String firstName) {
        return """
                {
                  "firstName": "%s",
                  "lastName": "Updated",
                  "email": "%s",
                  "phoneNumber": "+2547%s",
                  "salary": 30000.00,
                  "hireDate": "2025-01-01",
                  "departmentId": %d
                }
                """.formatted(firstName, "updated-" + UUID.randomUUID() + "@example.test",
                String.format("%08d", Math.floorMod(employee.getId(), 100_000_000L)),
                employee.getDepartment().getId());
    }

    private Employee createEmployee(String suffix) {
        String unique = UUID.randomUUID().toString().replace("-", "");
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Authorization Test Department " + unique.substring(0, 8))
                .code("AT" + unique.substring(0, 8).toUpperCase())
                .build());

        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Authorization")
                .lastName("Test")
                .email("employee-auth-" + unique + "@example.test")
                .phoneNumber("+2547" + unique.substring(0, 9))
                .salary(new BigDecimal("25000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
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
