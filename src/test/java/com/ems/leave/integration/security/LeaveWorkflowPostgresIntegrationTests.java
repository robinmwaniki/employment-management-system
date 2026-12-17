package com.ems.leave.integration.persistence;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.AccessRole;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.LeaveRequestEntity;
import com.ems.entity.LeaveStatus;
import com.ems.entity.LeaveType;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.LeaveRepository;
import com.ems.repository.UserRepository;
import com.ems.security.jwt.JwtService;
import com.ems.security.service.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises HR leave decisions and role boundaries through signed JWTs,
 * Spring MVC, the service layer, and disposable PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LeaveWorkflowPostgresIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private LeaveRepository leaveRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private JwtService jwtService;

    @Test
    @Transactional
    void hrManagerCanApprovePendingLeaveAndCannotApproveItTwice() throws Exception {
        Employee employee = createEmployee("leave-approve");
        User hrManager = createUser("leave-approver@example.test", Role.ROLE_HR_MANAGER, null);
        LeaveRequestEntity leave = createLeave(employee, LocalDate.of(2026, 12, 14));

        mockMvc.perform(put("/api/leaves/{id}/approve", leave.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(hrManager))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(leave.getId()))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(put("/api/leaves/{id}/approve", leave.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(hrManager))))
                .andExpect(status().isBadRequest());

        assertThatStatus(leave.getId(), LeaveStatus.APPROVED);
    }

    @Test
    @Transactional
    void hrManagerCanRejectPendingLeaveAndRejectedRequestRemainsRejected() throws Exception {
        Employee employee = createEmployee("leave-reject");
        User hrManager = createUser("leave-rejector@example.test", Role.ROLE_HR_MANAGER, null);
        LeaveRequestEntity leave = createLeave(employee, LocalDate.of(2026, 12, 21));

        mockMvc.perform(put("/api/leaves/{id}/reject", leave.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(hrManager))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(put("/api/leaves/{id}/approve", leave.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(hrManager))))
                .andExpect(status().isBadRequest());

        assertThatStatus(leave.getId(), LeaveStatus.REJECTED);
    }

    @Test
    @Transactional
    void employeeCannotApproveOrRejectStaffLeaveRequests() throws Exception {
        Employee employee = createEmployee("leave-role-boundary");
        User employeeUser = createUser("leave-employee@example.test", Role.ROLE_EMPLOYEE, employee);
        LeaveRequestEntity leave = createLeave(employee, LocalDate.of(2026, 12, 28));
        String token = tokenFor(employeeUser);

        mockMvc.perform(put("/api/leaves/{id}/approve", leave.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/leaves/{id}/reject", leave.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        assertThatStatus(leave.getId(), LeaveStatus.PENDING);
    }

    private Employee createEmployee(String suffix) {
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Leave workflow " + suffix)
                .code(("LW" + suffix.replace("-", "")).substring(0, 12).toUpperCase())
                .build());

        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Integration")
                .lastName("Employee")
                .email(suffix + "@example.test")
                .phoneNumber("+254700000801")
                .salary(new BigDecimal("65000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());
    }

    private User createUser(String username, Role role, Employee employee) {
        return userRepository.saveAndFlush(User.builder()
                .employee(employee)
                .username(username)
                .password("test-only-not-used-for-bearer-authentication")
                .role(role)
                .enabled(true)
                .accessRoles(Set.of(accessRoleRepository.findByCode(role.name()).orElseThrow()))
                .build());
    }

    private LeaveRequestEntity createLeave(Employee employee, LocalDate startDate) {
        return leaveRepository.saveAndFlush(LeaveRequestEntity.builder()
                .employee(employee)
                .leaveType(LeaveType.ANNUAL)
                .startDate(startDate)
                .endDate(startDate.plusDays(2))
                .reason("Synthetic PostgreSQL integration fixture")
                .status(LeaveStatus.PENDING)
                .appliedDate(LocalDate.of(2026, 12, 1))
                .build());
    }

    private String tokenFor(User user) {
        UserDetails details = userDetailsService.loadUserByUsername(user.getUsername());
        return jwtService.generateToken(details);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private void assertThatStatus(Long leaveId, LeaveStatus expected) {
        LeaveRequestEntity persisted = leaveRepository.findById(leaveId).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(persisted.getStatus()).isEqualTo(expected);
    }
}
