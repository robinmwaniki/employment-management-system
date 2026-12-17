package com.ems.integration.security;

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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers user-directory reads and account-management operations across
 * numeric compatibility and public-UUID routes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserAdministrationPermissionAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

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
    void userDirectoryReadRoutesRequireUserReadPermission() throws Exception {
        String suffix = suffix();
        String missingPublicId = UUID.randomUUID().toString();
        User manager = createUser("user-admin-reader-" + suffix + "@example.test",
                Set.of("user.read", "user.manage"));
        User reader = createUser("user-directory-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        User unrelated = createUser("user-directory-unrelated-" + suffix + "@example.test",
                Set.of("employee.read"));

        String managerToken = bearerToken(manager);
        String readerToken = bearerToken(reader);
        String unrelatedToken = bearerToken(unrelated);

        List<Route> routes = List.of(
                new Route("GET", "/api/users", null, 200),
                new Route("GET", "/api/users/public/" + missingPublicId, null, 404)
        );

        for (Route route : routes) {
            perform(route, managerToken).andExpect(status().is(route.allowedStatus()));
            perform(route, readerToken).andExpect(status().is(route.allowedStatus()));
            perform(route, unrelatedToken).andExpect(status().isForbidden());
            perform(route, null).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @Transactional
    void userCreateAndAccountMutationsRequireUserManagePermission() throws Exception {
        String suffix = suffix();
        String missingPublicId = UUID.randomUUID().toString();
        User manager = createUser("user-manager-" + suffix + "@example.test",
                Set.of("user.read", "user.manage"));
        User reader = createUser("user-manage-reader-" + suffix + "@example.test",
                Set.of("user.read"));
        User unrelated = createUser("user-manage-unrelated-" + suffix + "@example.test",
                Set.of("employee.read"));

        Employee employee = createEmployee(suffix);
        String createBody = """
                {
                  "employeePublicId": "%s",
                  "username": "created-user-%s",
                  "password": "synthetic-test-password",
                  "role": "ROLE_EMPLOYEE"
                }
                """.formatted(employee.getPublicId(), suffix);
        String updateBody = """
                {
                  "employeePublicId": "%s",
                  "username": "updated-user-%s",
                  "password": "synthetic-test-password",
                  "role": "ROLE_EMPLOYEE"
                }
                """.formatted(employee.getPublicId(), suffix);

        List<Route> routes = List.of(
                new Route("POST", "/api/users", createBody, 201),
                new Route("PUT", "/api/users/" + Long.MAX_VALUE, updateBody, 404),
                new Route("PUT", "/api/users/public/" + missingPublicId, updateBody, 404),
                new Route("POST", "/api/users/" + Long.MAX_VALUE + "/enable", null, 404),
                new Route("POST", "/api/users/" + Long.MAX_VALUE + "/disable", null, 404),
                new Route("DELETE", "/api/users/" + Long.MAX_VALUE, null, 404),
                new Route("POST", "/api/users/public/" + missingPublicId + "/enable", null, 404),
                new Route("POST", "/api/users/public/" + missingPublicId + "/disable", null, 404),
                new Route("DELETE", "/api/users/public/" + missingPublicId, null, 404)
        );

        for (Route route : routes) {
            perform(route, bearerToken(manager))
                    .andExpect(status().is(route.allowedStatus()));
            perform(route, bearerToken(reader)).andExpect(status().isForbidden());
            perform(route, bearerToken(unrelated)).andExpect(status().isForbidden());
            perform(route, null).andExpect(status().isUnauthorized());
        }
    }

    private org.springframework.test.web.servlet.ResultActions perform(
            Route route, String bearerToken) throws Exception {
        MockHttpServletRequestBuilder request = request(
                HttpMethod.valueOf(route.method()), route.path());

        if (bearerToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearerToken);
        }
        if (route.body() != null) {
            request.contentType(MediaType.APPLICATION_JSON)
                    .content(route.body());
        }
        return mockMvc.perform(request);
    }

    private User createUser(String username, Set<String> permissionCodes) {
        String suffix = suffix();
        AccessBundle bundle = new AccessBundle();
        bundle.setCode("USER_ROUTE_TEST_BUNDLE_" + suffix);
        bundle.setName("User route test bundle");
        bundle.setDescription("Synthetic bundle for user authorization tests.");
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissionCodes.stream()
                .map(code -> permissionRepository.findById(code).orElseThrow())
                .collect(java.util.stream.Collectors.toSet()));
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("USER_ROUTE_TEST_ROLE_" + suffix);
        role.setName("User route test role");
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

    private Employee createEmployee(String suffix) {
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("User administration test department " + suffix)
                .code("UA" + suffix)
                .build());
        String unique = UUID.randomUUID().toString().replace("-", "");
        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("User")
                .lastName("Administration " + suffix)
                .email("user-administration-" + unique + "@example.test")
                .phoneNumber("+2547" + unique.replaceAll("[a-f]", "0").substring(0, 8))
                .salary(new BigDecimal("25000.00"))
                .hireDate(LocalDate.of(2025, 1, 15))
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

    private record Route(String method, String path, String body, int allowedStatus) {
    }
}
