package com.ems.service.impl;

import com.ems.entity.Employee;
import com.ems.entity.LeaveRequestEntity;
import com.ems.entity.LeaveStatus;
import com.ems.entity.Payroll;
import com.ems.entity.User;
import com.ems.payroll.service.KenyanPayrollCalculator;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.LeaveRepository;
import com.ems.repository.PayrollRepository;
import com.ems.repository.UserRepository;
import com.ems.service.interfaces.EmailService;
import com.ems.service.interfaces.SystemLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regression tests for employee self-service ownership boundaries.
 */
@ExtendWith(MockitoExtension.class)
class SelfServiceOwnershipTests {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private PayrollRepository payrollRepository;

    @Mock
    private SystemLogService systemLogService;

    @Mock
    private EmailService emailService;

    @Mock
    private KenyanPayrollCalculator payrollCalculator;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PayrollServiceImpl payrollService;

    @Mock
    private LeaveRepository leaveRepository;

    @InjectMocks
    private LeaveServiceImpl leaveService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Employee employee) {
        User user = mock(User.class);
        when(user.getEmployee()).thenReturn(employee);
        when(userRepository.findByUsername("employee-10")).thenReturn(Optional.of(user));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "employee-10",
                        "N/A",
                        List.of(
                                new SimpleGrantedAuthority("payroll.self.read"),
                                new SimpleGrantedAuthority("leave.self.cancel"),
                                new SimpleGrantedAuthority("leave.self.read"))));
        SecurityContextHolder.setContext(context);
    }

    @Test
    void employeeCannotReadAnotherEmployeesPayrollEvenWhenRequestIdNamesPayrollOwner() {
        Employee authenticatedEmployee = Employee.builder().id(10L).build();
        Employee payrollOwner = Employee.builder().id(20L).build();
        Payroll payroll = Payroll.builder()
                .id(501L)
                .employee(payrollOwner)
                .build();
        authenticateAs(authenticatedEmployee);
        when(payrollRepository.findById(501L)).thenReturn(Optional.of(payroll));

        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayroll(20L, 501L));

        verify(payrollRepository).findById(501L);
        verify(userRepository).findByUsername("employee-10");
    }

    @Test
    void employeeCannotCancelAnotherEmployeesLeaveRequestByPublicUuidEvenWhenRequestIdMatchesOwner() {
        UUID leavePublicId = UUID.randomUUID();
        Employee authenticatedEmployee = Employee.builder().id(10L).build();
        Employee leaveOwner = Employee.builder().id(20L).build();
        LeaveRequestEntity leave = LeaveRequestEntity.builder()
                .id(602L)
                .employee(leaveOwner)
                .status(LeaveStatus.PENDING)
                .build();
        authenticateAs(authenticatedEmployee);
        when(leaveRepository.findByPublicId(leavePublicId)).thenReturn(Optional.of(leave));

        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelOwnLeave(leavePublicId, 20L));

        verify(leaveRepository, never()).saveAndFlush(leave);
        verify(systemLogService, never()).saveLog(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
        verify(emailService, never()).sendEmail(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void employeeCanCancelOwnPendingLeaveRequestByPublicUuidDespiteForgedRequestEmployeeId() {
        UUID leavePublicId = UUID.randomUUID();
        Employee authenticatedEmployee = Employee.builder()
                .id(10L)
                .firstName("Amina")
                .lastName("Otieno")
                .email("amina@example.test")
                .build();
        LeaveRequestEntity leave = LeaveRequestEntity.builder()
                .id(603L)
                .employee(authenticatedEmployee)
                .status(LeaveStatus.PENDING)
                .build();
        authenticateAs(authenticatedEmployee);
        when(leaveRepository.findByPublicId(leavePublicId)).thenReturn(Optional.of(leave));
        when(leaveRepository.saveAndFlush(leave)).thenReturn(leave);

        leaveService.cancelOwnLeave(leavePublicId, 20L);

        assertEquals(LeaveStatus.CANCELLED, leave.getStatus());
        verify(leaveRepository).saveAndFlush(leave);
        verify(systemLogService).saveLog(
                "Amina Otieno", "EMPLOYEE", "CANCEL LEAVE", "Cancelled leave request");
        verify(emailService).sendEmail(
                "amina@example.test",
                "Leave Cancelled",
                "Dear Amina,\n\nYour leave request has been cancelled successfully.");
    }

    @Test
    void employeeCannotCancelAnotherEmployeesLeaveRequestByNumericId() {
        Employee authenticatedEmployee = Employee.builder().id(10L).build();
        Employee leaveOwner = Employee.builder().id(20L).build();
        LeaveRequestEntity leave = LeaveRequestEntity.builder()
                .id(601L)
                .employee(leaveOwner)
                .status(LeaveStatus.PENDING)
                .build();
        authenticateAs(authenticatedEmployee);
        when(leaveRepository.findById(601L)).thenReturn(Optional.of(leave));

        assertThrows(ResourceNotFoundException.class,
                () -> leaveService.cancelOwnLeave(601L, 20L));

        verify(leaveRepository, never()).saveAndFlush(leave);
        verify(systemLogService, never()).saveLog(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
        verify(emailService, never()).sendEmail(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }


    @Test
    void employeeCannotReadAnotherEmployeesPayrollByPublicUuid() {
        UUID payrollPublicId = UUID.randomUUID();
        Employee authenticatedEmployee = Employee.builder().id(10L).build();
        Employee payrollOwner = Employee.builder().id(20L).build();
        Payroll payroll = Payroll.builder()
                .id(502L)
                .employee(payrollOwner)
                .build();
        ReflectionTestUtils.setField(payroll, "publicId", payrollPublicId);
        authenticateAs(authenticatedEmployee);
        when(payrollRepository.findByPublicId(payrollPublicId)).thenReturn(Optional.of(payroll));

        assertThrows(ResourceNotFoundException.class,
                () -> payrollService.getEmployeePayroll(20L, payrollPublicId));

        verify(payrollRepository).findByPublicId(payrollPublicId);
        verify(userRepository).findByUsername("employee-10");
    }

    @Test
    void employeePayrollListUsesAuthenticatedEmployeeInsteadOfForgedRequestId() {
        Employee authenticatedEmployee = Employee.builder().id(10L).build();
        authenticateAs(authenticatedEmployee);
        when(payrollRepository.findByEmployee(authenticatedEmployee, PageRequest.of(0, 12)))
                .thenReturn(Page.empty());

        Page<?> result = payrollService.getEmployeePayrolls(20L, 0, 12);

        assertEquals(0, result.getTotalElements());
        verify(payrollRepository).findByEmployee(authenticatedEmployee, PageRequest.of(0, 12));
        verify(userRepository).findByUsername("employee-10");
        verify(payrollRepository, never()).findByEmployee(
                org.mockito.ArgumentMatchers.argThat(employee -> employee.getId().equals(20L)),
                org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class));
    }


    @Test
    void employeeLeaveListUsesAuthenticatedEmployeeInsteadOfForgedRequestId() {
        Employee authenticatedEmployee = Employee.builder().id(10L).build();
        authenticateAs(authenticatedEmployee);
        when(leaveRepository.findByEmployee(authenticatedEmployee, PageRequest.of(0, 12)))
                .thenReturn(Page.empty());

        Page<?> result = leaveService.getEmployeeLeaves(20L, 0, 12);

        assertEquals(0, result.getTotalElements());
        verify(leaveRepository).findByEmployee(authenticatedEmployee, PageRequest.of(0, 12));
        verify(userRepository).findByUsername("employee-10");
        verify(leaveRepository, never()).findByEmployee(
                org.mockito.ArgumentMatchers.argThat(employee -> employee.getId().equals(20L)),
                org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class));
    }

}
