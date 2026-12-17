package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Role;
import com.ems.entity.SystemLog;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.repository.SystemLogRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies that authenticated employees are admitted to domain APIs only when
 * their assigned access bundles grant the exact operation permission.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DomainPermissionAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private SystemLogRepository systemLogRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;


    @Test
    @Transactional
    void staffAttendanceCheckInRequiresAttendanceManageForBothEmployeeReferences()
            throws Exception {
        User manager = createEmployeeUser("attendance-checkin-manager@example.test",
                Set.of("attendance.manage"));
        User reader = createEmployeeUser("attendance-checkin-reader@example.test",
                Set.of("attendance.read"));
        User unrelated = createEmployeeUser("attendance-checkin-unrelated@example.test",
                Set.of("employee.read"));

        String managerToken = tokenFor(manager.getUsername());
        String readerToken = tokenFor(reader.getUsername());
        String unrelatedToken = tokenFor(unrelated.getUsername());
        String numericBody = "{\"employeeId\":" + Long.MAX_VALUE + "}";
        String publicBody = "{\"employeePublicId\":\""
                + java.util.UUID.randomUUID() + "\"}";

        for (String body : java.util.List.of(numericBody, publicBody)) {
            mockMvc.perform(post("/api/attendance/check-in")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());

            mockMvc.perform(post("/api/attendance/check-in")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/attendance/check-in")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/attendance/check-in")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    @Transactional
    void employeeWithAttendanceReadPermissionCanReadAttendanceButNotPayroll()
            throws Exception {
        User employee = createEmployeeUser("domain-permission-reader@example.test",
                Set.of("attendance.read"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/attendance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/payroll")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/attendance/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": 1,
                                  "username": "unauthorized-user-create@example.test",
                                  "password": "NotUsed123!",
                                  "role": "ROLE_EMPLOYEE"
                                }
                                """))
                .andExpect(status().isForbidden());
    }


    @Test
    @Transactional
    void staffAttendanceCheckOutNumericAndPublicEmployeeRoutesRequireAttendanceManage()
            throws Exception {
        User manager = createEmployeeUser("attendance-checkout-manager@example.test",
                Set.of("attendance.manage"));
        User reader = createEmployeeUser("attendance-checkout-reader@example.test",
                Set.of("attendance.read"));
        String managerToken = tokenFor(manager.getUsername());
        String readerToken = tokenFor(reader.getUsername());
        String publicEmployeeId = java.util.UUID.randomUUID().toString();
        String numericRoute = "/api/attendance/check-out/" + Long.MAX_VALUE;
        String publicRoute = "/api/attendance/check-out/public/" + publicEmployeeId;

        // An authorized caller reaches the service layer; the deliberately
        // nonexistent employee produces 404 rather than an authorization error.
        mockMvc.perform(put(numericRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(put(publicRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isNotFound());

        // Read permission alone cannot invoke either staff check-out alias.
        mockMvc.perform(put(numericRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(publicRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
                .andExpect(status().isForbidden());

        // Both aliases remain protected by the authenticated URL filter chain.
        mockMvc.perform(put(numericRoute)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(publicRoute)).andExpect(status().isUnauthorized());
    }


    @Test
    @Transactional
    void employeeDirectoryListAndNumericAndPublicIdRoutesRequireEmployeeRead()
            throws Exception {
        User reader = createEmployeeUser("employee-directory-reader@example.test",
                Set.of("employee.read"));
        User attendanceOnly = createEmployeeUser("employee-directory-attendance@example.test",
                Set.of("attendance.read"));
        String readerToken = tokenFor(reader.getUsername());
        String attendanceToken = tokenFor(attendanceOnly.getUsername());
        String publicEmployeeId = java.util.UUID.randomUUID().toString();
        String numericRoute = "/api/employees/" + Long.MAX_VALUE;
        String publicRoute = "/api/employees/public/" + publicEmployeeId;

        mockMvc.perform(get("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get(numericRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(publicRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/employees/public/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendanceToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(numericRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendanceToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(publicRoute)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendanceToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/employees")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(numericRoute)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(publicRoute)).andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void employeeWithoutDomainPermissionCannotReadAttendanceOrLeave()
            throws Exception {
        User employee = createEmployeeUser("domain-permission-denied@example.test",
                Set.of());
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/attendance")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/leaves")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void departmentReadPermissionIsRequiredEvenForEmployeeCompatibilityRole()
            throws Exception {
        User employeeWithoutPermission = createEmployeeUser(
                "domain-department-denied@example.test", Set.of());
        String deniedToken = tokenFor(employeeWithoutPermission.getUsername());

        mockMvc.perform(get("/api/departments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + deniedToken))
                .andExpect(status().isForbidden());

        User employeeWithPermission = createEmployeeUser(
                "domain-department-reader@example.test", Set.of("department.read"));
        String allowedToken = tokenFor(employeeWithPermission.getUsername());

        mockMvc.perform(get("/api/departments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + allowedToken))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    void customReportsPermissionGrantsReportsButNotUserAdministration()
            throws Exception {
        User employee = createEmployeeUser("domain-report-reader@example.test",
                Set.of("reports.read"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/reports/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void customUserReadPermissionGrantsReadOnlyUserDirectoryAccess()
            throws Exception {
        User employee = createEmployeeUser("domain-user-reader@example.test",
                Set.of("user.read"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": 1,
                                  "username": "unauthorized-user-create@example.test",
                                  "password": "NotUsed123!",
                                  "role": "ROLE_EMPLOYEE"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void customNotificationReadPermissionCannotMutateNotifications()
            throws Exception {
        User employee = createEmployeeUser("domain-notification-reader@example.test",
                Set.of("notification.read"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void customSettingsPermissionCanReadCompanyProfileWithoutAdministratorRole()
            throws Exception {
        User employee = createEmployeeUser("domain-settings-reader@example.test",
                Set.of("settings.manage"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/company-profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    void revokingPermissionDeniesTheNextRequestUsingTheSameBearerToken()
            throws Exception {
        User employee = createEmployeeUser("domain-revocation-reader@example.test",
                Set.of("reports.read"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/reports/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        AccessBundle assignedBundle = employee.getAccessRoles().iterator().next()
                .getBundles().iterator().next();
        assignedBundle.setPermissions(new java.util.HashSet<>());
        accessBundleRepository.saveAndFlush(assignedBundle);
        entityManager.clear();

        // The JWT has not expired and is unchanged. The filter must reload the
        // persisted access graph rather than trusting its original permission claim.
        mockMvc.perform(get("/api/reports/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void accessReadPermissionAllowsCatalogReadsButCannotMutateAccessConfiguration()
            throws Exception {
        mockMvc.perform(get("/api/access/permissions"))
                .andExpect(status().isUnauthorized());

        User employeeWithoutAccessRead = createEmployeeUser(
                "access-catalog-denied@example.test", Set.of());
        mockMvc.perform(get("/api/access/permissions")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenFor(employeeWithoutAccessRead.getUsername())))
                .andExpect(status().isForbidden());

        User employee = createEmployeeUser("access-read-only@example.test",
                Set.of("access.read"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(get("/api/access/permissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/access/bundles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/access/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        String bundleRequest = """
                {
                  "code": "READ_ONLY_TEST_BUNDLE",
                  "name": "Read only test bundle",
                  "description": "Must not be created by a read-only user.",
                  "permissionCodes": ["employee.read"]
                }
                """;
        String roleRequest = """
                {
                  "code": "READ_ONLY_TEST_ROLE",
                  "name": "Read only test role",
                  "description": "Must not be created by a read-only user.",
                  "bundleIds": [1]
                }
                """;
        String assignmentRequest = """
                {
                  "roleIds": [1],
                  "rolePublicIds": []
                }
                """;
        String authHeader = "Bearer " + token;
        String publicId = java.util.UUID.randomUUID().toString();

        mockMvc.perform(post("/api/access/bundles")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bundleRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/access/bundles/1")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bundleRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/access/bundles/by-public-id/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bundleRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/access/bundles/1")
                        .header(HttpHeaders.AUTHORIZATION, authHeader))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/access/bundles/by-public-id/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, authHeader))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/access/roles")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roleRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/access/roles/1")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roleRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/access/roles/by-public-id/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roleRequest))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/access/roles/1")
                        .header(HttpHeaders.AUTHORIZATION, authHeader))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/access/roles/by-public-id/" + publicId)
                        .header(HttpHeaders.AUTHORIZATION, authHeader))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/access/users/" + publicId + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignmentRequest))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void accessManagePermissionCanCreateAccessBundle()
            throws Exception {
        User employee = createEmployeeUser("access-manager@example.test",
                Set.of("access.manage"));
        String token = tokenFor(employee.getUsername());

        mockMvc.perform(post("/api/access/bundles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "TEST_CREATED_BUNDLE",
                                  "name": "Test created bundle",
                                  "description": "Created by a user with access.manage.",
                                  "permissionCodes": ["employee.read"]
                                }
                                """))
                .andExpect(status().isCreated());

        SystemLog audit = systemLogRepository.findAll().stream()
                .filter(entry -> "CREATE ACCESS BUNDLE".equals(entry.getAction()))
                .filter(entry -> entry.getDescription().contains("TEST_CREATED_BUNDLE"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Access bundle audit event was not persisted"));

        org.junit.jupiter.api.Assertions.assertEquals(employee.getUsername(), audit.getUsername());
        org.junit.jupiter.api.Assertions.assertNotNull(audit.getRole());
        org.junit.jupiter.api.Assertions.assertNotNull(audit.getCreatedAt());
        org.junit.jupiter.api.Assertions.assertTrue(
                audit.getDescription().contains("employee.read"),
                "Audit entry must capture the assigned permission state");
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
}
