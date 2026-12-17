package com.ems.leave.integration.persistence;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.LeaveRequest;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.LeaveRequestEntity;
import com.ems.entity.LeaveStatus;
import com.ems.entity.LeaveType;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.LeaveRepository;
import com.ems.service.impl.LeaveServiceImpl;
import com.ems.service.interfaces.EmailService;
import com.ems.service.interfaces.SystemLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies leave-date overlap rules against the real PostgreSQL schema.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@WithMockUser(authorities = "leave.create")
class LeaveOverlapPostgresIntegrationTests {

    private static final LocalDate START = LocalDate.of(2027, 1, 12);
    private static final LocalDate END = LocalDate.of(2027, 1, 15);

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private LeaveRepository leaveRepository;

    @Autowired
    private LeaveServiceImpl leaveService;

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private SystemLogService systemLogService;

    @BeforeEach
    void authenticateLeaveApplicant() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "leave-overlap-test", "not-used",
                        List.of(new SimpleGrantedAuthority("leave.create"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void pendingAndApprovedRequestsPreventOverlappingLeaveApplications() {
        for (LeaveStatus blockingStatus : new LeaveStatus[]{
                LeaveStatus.PENDING, LeaveStatus.APPROVED}) {
            Employee employee = createEmployee();
            createLeave(employee, blockingStatus, START, END);

            assertThatThrownBy(() -> leaveService.applyLeave(requestFor(employee)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("already has a leave request");

            assertThat(leaveRepository.findByEmployee(employee,
                    org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                    .hasSize(1);
        }
    }

    @Test
    @Transactional
    void rejectedAndCancelledRequestsDoNotPreventOverlappingLeaveApplications() {
        for (LeaveStatus nonBlockingStatus : new LeaveStatus[]{
                LeaveStatus.REJECTED, LeaveStatus.CANCELLED}) {
            Employee employee = createEmployee();
            createLeave(employee, nonBlockingStatus, START, END);

            var created = leaveService.applyLeave(requestFor(employee));

            assertThat(created.getStatus()).isEqualTo(LeaveStatus.PENDING);
            assertThat(leaveRepository.findByEmployee(employee,
                    org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                    .hasSize(2);
        }
    }

    @Test
    @Transactional
    void adjacentNonOverlappingDatesAreAllowed() {
        Employee employee = createEmployee();
        createLeave(employee, LeaveStatus.APPROVED,
                START.minusDays(4), START.minusDays(1));

        var created = leaveService.applyLeave(requestFor(employee));

        assertThat(created.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(leaveRepository.findByEmployee(employee,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                .hasSize(2);
    }

    private Employee createEmployee() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Leave overlap " + suffix)
                .code("LO" + suffix.toUpperCase())
                .build());

        String phoneSuffix = String.format("%08d", Math.floorMod(UUID.randomUUID().hashCode(), 100_000_000));

        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Integration")
                .lastName("Leave")
                .email("leave-overlap-" + suffix + "@example.test")
                .phoneNumber("+2547" + phoneSuffix)
                .salary(new BigDecimal("65000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());
    }

    private LeaveRequestEntity createLeave(
            Employee employee, LeaveStatus status, LocalDate start, LocalDate end) {
        return leaveRepository.saveAndFlush(LeaveRequestEntity.builder()
                .employee(employee)
                .leaveType(LeaveType.ANNUAL)
                .startDate(start)
                .endDate(end)
                .reason("Synthetic PostgreSQL overlap fixture")
                .status(status)
                .appliedDate(LocalDate.of(2026, 12, 1))
                .build());
    }

    private LeaveRequest requestFor(Employee employee) {
        LeaveRequest request = new LeaveRequest();
        request.setEmployeeId(employee.getId());
        request.setLeaveType(LeaveType.ANNUAL);
        request.setStartDate(START);
        request.setEndDate(END);
        request.setReason("Synthetic PostgreSQL overlap application");
        return request;
    }
}
