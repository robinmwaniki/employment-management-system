package com.ems.employee.integration.security;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies employee profile isolation and that /auth/me exposes only the
 * effective permissions persisted in the user's assigned access bundles.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MeProfileBearerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void employeeCanReadAndUpdateOnlyItsOwnContactProfile() throws Exception {

        Department department = departmentRepository.saveAndFlush(
                Department.builder()
                        .name("Profile Integration Department")
                        .code("PRID")
                        .build());

        Employee employee = createEmployee(
                department,
                "Profile",
                "Before",
                "profile-before@example.test",
                "+254700000601");
        Employee other = createEmployee(
                department,
                "Profile",
                "Other",
                "profile-other@example.test",
                "+254700000602");

        createEmployeeUser(employee, "profile-owner@example.test");
        createEmployeeUser(other, "profile-other@example.test");

        String token = tokenFor("profile-owner@example.test");

        mockMvc.perform(get("/api/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(employee.getId()))
                .andExpect(jsonPath("$.firstName").value("Profile"))
                .andExpect(jsonPath("$.email").value("profile-before@example.test"));

        mockMvc.perform(put("/api/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Updated",
                                  "lastName": "Employee",
                                  "email": "profile-updated@example.test",
                                  "phoneNumber": "+254700000699"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(employee.getId()))
                .andExpect(jsonPath("$.firstName").value("Updated"))
                .andExpect(jsonPath("$.lastName").value("Employee"))
                .andExpect(jsonPath("$.email").value("profile-updated@example.test"))
                .andExpect(jsonPath("$.phoneNumber").value("+254700000699"));

        Employee persisted = employeeRepository.findById(employee.getId()).orElseThrow();
        Employee untouched = employeeRepository.findById(other.getId()).orElseThrow();

        assertEquals(new BigDecimal("50000.00"), persisted.getSalary());
        assertEquals(department.getId(), persisted.getDepartment().getId());
        assertEquals(LocalDate.of(2025, 1, 1), persisted.getHireDate());
        assertEquals("profile-other@example.test", untouched.getEmail());
        assertEquals("Profile", untouched.getFirstName());
    }

    @Test
    @Transactional
    void meEndpointReturnsEffectivePermissionsFromPersistedBundles() throws Exception {

        Permission permission = new Permission();
        permission.setCode("employee.read");
        permission.setDomain("employee");
        permission.setAction("read");
        permission.setDescription("View employee records");
        permissionRepository.saveAndFlush(permission);

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("TEST_EMPLOYEE_READ");
        bundle.setName("Test employee read");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permission));
        accessBundleRepository.saveAndFlush(bundle);

        AccessRole accessRole = new AccessRole();
        accessRole.setCode("TEST_CUSTOM_ROLE");
        accessRole.setName("Test custom role");
        accessRole.setBuiltIn(false);
        accessRole.setBundles(Set.of(bundle));
        accessRoleRepository.saveAndFlush(accessRole);

        userRepository.saveAndFlush(User.builder()
                .username("permission-owner@example.test")
                .password("test-only-not-used-for-bearer-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(accessRole))
                .build());

        String token = tokenFor("permission-owner@example.test");

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("permission-owner@example.test"))
                .andExpect(jsonPath("$.role").value("ROLE_EMPLOYEE"))
                .andExpect(jsonPath("$.permissions.length()").value(1))
                .andExpect(jsonPath("$.permissions[0]").value("employee.read"));
    }

    @Test
    @Transactional
    void employeeWithAccessManageCanReadAndManageAccessCatalogue() throws Exception {

        Permission permission = permissionRepository.findById("access.manage")
                .orElseThrow();

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("TEST_ACCESS_MANAGER_BUNDLE");
        bundle.setName("Test access manager");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(permission));
        accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("TEST_ACCESS_MANAGER_ROLE");
        role.setName("Test access manager role");
        role.setBuiltIn(false);
        role.setBundles(Set.of(bundle));
        accessRoleRepository.saveAndFlush(role);

        userRepository.saveAndFlush(User.builder()
                .username("employee-access-manager@example.test")
                .password("test-only-not-used-for-bearer-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(role))
                .build());

        String token = tokenFor("employee-access-manager@example.test");

        mockMvc.perform(get("/api/access/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'TEST_ACCESS_MANAGER_ROLE')]").exists());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/access/bundles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "TEST_CREATED_BUNDLE",
                                  "name": "Test created bundle",
                                  "description": "Created by a permission-authorized employee",
                                  "permissionCodes": ["employee.read"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("TEST_CREATED_BUNDLE"));
    }

    @Test
    @Transactional
    void employeeWithoutAccessPermissionCannotReadAccessCatalogue() throws Exception {

        Department department = departmentRepository.saveAndFlush(
                Department.builder()
                        .name("Access Denial Department")
                        .code("ADID")
                        .build());
        Employee employee = createEmployee(
                department,
                "Access",
                "Denied",
                "access-denied@example.test",
                "+254700000691");
        createEmployeeUser(employee, "access-denied@example.test");

        mockMvc.perform(get("/api/access/roles")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenFor("access-denied@example.test")))
                .andExpect(status().isForbidden());
    }

    private Employee createEmployee(
            Department department,
            String firstName,
            String lastName,
            String email,
            String phoneNumber) {

        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .phoneNumber(phoneNumber)
                .salary(new BigDecimal("50000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());
    }

    private void createEmployeeUser(Employee employee, String username) {

        userRepository.saveAndFlush(User.builder()
                .employee(employee)
                .username(username)
                .password("test-only-not-used-for-bearer-authentication")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(java.util.Set.of(accessRoleRepository.findByCode("ROLE_EMPLOYEE").orElseThrow()))
                .build());
    }

    private String tokenFor(String username) {

        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
        return jwtService.generateToken(userDetails);
    }
}
