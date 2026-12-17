package com.ems.attendance.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Attendance;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.AttendanceRepository;
import com.ems.department.repository.DepartmentRepository;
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
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies attendance read permissions across collection, numeric-ID and UUID routes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AttendancePermissionAuthorizationIntegrationTest {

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
    private AttendanceRepository attendanceRepository;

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
    void attendanceReadPermissionProtectsCollectionAndBothIdentifierForms() throws Exception {
        Attendance attendance = createAttendance();
        User reader = createEmployeeUser("attendance-read-reader-" + suffix() + "@example.test",
                Set.of("attendance.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));

        mockMvc.perform(get("/api/attendance")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance/" + attendance.getId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/attendance/public/" + attendance.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isOk());

        User denied = createEmployeeUser("attendance-read-denied-" + suffix() + "@example.test",
                Set.of());
        String deniedToken = bearer(tokenFor(denied.getUsername()));
        mockMvc.perform(get("/api/attendance")
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attendance/" + attendance.getId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/attendance/public/" + attendance.getPublicId())
                        .header(HttpHeaders.AUTHORIZATION, deniedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/attendance"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/attendance/" + attendance.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/attendance/public/" + attendance.getPublicId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void publicUuidLookupRejectsMalformedAndUnknownAttendanceIdentifiers() throws Exception {
        User reader = createEmployeeUser("attendance-public-uuid-reader-" + suffix() + "@example.test",
                Set.of("attendance.read"));
        String readerToken = bearer(tokenFor(reader.getUsername()));

        mockMvc.perform(get("/api/attendance/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/attendance/public/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, readerToken))
                .andExpect(status().isNotFound());
    }

    private Attendance createAttendance() {
        String unique = suffix();
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Attendance Authorization Department " + unique)
                .code("AAD" + unique.substring(0, 8).toUpperCase())
                .build());
        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Attendance")
                .lastName("Authorization")
                .email("attendance-employee-" + unique + "@example.test")
                .phoneNumber("+2547" + unique.replace("-", "").substring(0, 9))
                .salary(new BigDecimal("25000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());
        return attendanceRepository.saveAndFlush(Attendance.builder()
                .employee(employee)
                .attendanceDate(LocalDate.now())
                .late(false)
                .overtime(false)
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

    private static String suffix() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
