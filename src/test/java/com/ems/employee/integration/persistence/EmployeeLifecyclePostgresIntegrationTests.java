package com.ems.employee.integration.persistence;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import com.ems.security.service.AccessRoleAssignmentService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises employee create/update/delete through the real JWT, REST,
 * service, Liquibase schema and PostgreSQL Testcontainers database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EmployeeLifecyclePostgresIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AccessRoleAssignmentService accessRoleAssignmentService;

    @Test
    @Transactional
    void hrAdministratorCanCreateUpdateAndDeleteEmployeeWithoutLosingOmittedStatutoryIdentifiers()
            throws Exception {
        Department originalDepartment = departmentRepository.saveAndFlush(Department.builder()
                .name("Employee Lifecycle Original")
                .code("ELOR")
                .build());
        Department targetDepartment = departmentRepository.saveAndFlush(Department.builder()
                .name("Employee Lifecycle Target")
                .code("ELTG")
                .build());

        User administrator = User.builder()
                .username("employee-lifecycle-admin@example.test")
                .password("test-only-not-used-for-bearer-authentication")
                .role(Role.ROLE_ADMIN)
                .enabled(true)
                .build();
        accessRoleAssignmentService.synchronizeBuiltInRole(administrator);
        administrator = userRepository.saveAndFlush(administrator);
        String token = "Bearer " + jwtService.generateToken(
                userDetailsService.loadUserByUsername(administrator.getUsername()));

        mockMvc.perform(post("/api/employees")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Lifecycle",
                                  "lastName": "Employee",
                                  "email": "employee-lifecycle@example.test",
                                  "phoneNumber": "+254700000981",
                                  "salary": 85000.00,
                                  "hireDate": "2025-02-03",
                                  "departmentId": %d,
                                  "kraPin": "A001234567Z",
                                  "nssfNumber": "NSSF-EL-001",
                                  "shaNumber": "SHA-EL-001"
                                }
                                """.formatted(originalDepartment.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("Lifecycle"))
                .andExpect(jsonPath("$.departmentId").value(originalDepartment.getId()));

        Employee created = employeeRepository.findByEmail("employee-lifecycle@example.test")
                .orElseThrow();
        Long employeeId = created.getId();
        assertEquals("A001234567Z", created.getKraPin());
        assertEquals("NSSF-EL-001", created.getNssfNumber());
        assertEquals("SHA-EL-001", created.getShaNumber());

        mockMvc.perform(put("/api/employees/{id}", employeeId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Updated",
                                  "lastName": "Employee",
                                  "email": "employee-lifecycle-updated@example.test",
                                  "phoneNumber": "+254700000982",
                                  "salary": 92000.00,
                                  "hireDate": "2025-02-03",
                                  "departmentId": %d
                                }
                                """.formatted(targetDepartment.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Updated"))
                .andExpect(jsonPath("$.departmentId").value(targetDepartment.getId()));

        entityManager.flush();
        entityManager.clear();

        Employee updated = employeeRepository.findById(employeeId).orElseThrow();
        assertEquals("employee-lifecycle-updated@example.test", updated.getEmail());
        assertEquals("+254700000982", updated.getPhoneNumber());
        assertEquals(0, new BigDecimal("92000.00").compareTo(updated.getSalary()));
        assertEquals(targetDepartment.getId(), updated.getDepartment().getId());
        assertEquals("A001234567Z", updated.getKraPin(),
                "Omitted KRA PIN must be preserved for older clients.");
        assertEquals("NSSF-EL-001", updated.getNssfNumber());
        assertEquals("SHA-EL-001", updated.getShaNumber());

        mockMvc.perform(delete("/api/employees/{id}", employeeId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());

        assertFalse(employeeRepository.existsById(employeeId));
        assertTrue(departmentRepository.existsById(originalDepartment.getId()));
        assertTrue(departmentRepository.existsById(targetDepartment.getId()));
    }
}