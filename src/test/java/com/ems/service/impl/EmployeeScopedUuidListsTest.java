package com.ems.service.impl;

import com.ems.entity.Employee;
import com.ems.payroll.service.KenyanPayrollCalculator;
import com.ems.repository.AttendanceRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.LeaveRepository;
import com.ems.repository.PayrollRepository;
import com.ems.repository.PerformanceRepository;
import com.ems.service.interfaces.EmailService;
import com.ems.notification.service.NotificationService;
import com.ems.service.interfaces.SystemLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeScopedUuidListsTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private AttendanceRepository attendanceRepository;
    @Mock private LeaveRepository leaveRepository;
    @Mock private PayrollRepository payrollRepository;
    @Mock private PerformanceRepository performanceRepository;
    @Mock private SystemLogService systemLogService;
    @Mock private EmailService emailService;
    @Mock private NotificationService notificationService;
    @Mock private KenyanPayrollCalculator payrollCalculator;

    @InjectMocks private AttendanceServiceImpl attendanceService;
    @InjectMocks private LeaveServiceImpl leaveService;
    @InjectMocks private PayrollServiceImpl payrollService;
    @InjectMocks private PerformanceServiceImpl performanceService;

    @Test
    void attendanceListResolvesEmployeeByPublicUuid() {
        UUID publicId = UUID.randomUUID();
        Employee employee = Employee.builder().build();
        when(employeeRepository.findByPublicId(publicId)).thenReturn(Optional.of(employee));
        when(attendanceRepository.findByEmployee(eq(employee), any(Pageable.class)))
                .thenReturn(Page.empty());

        assertTrue(attendanceService.getEmployeeAttendanceByPublicId(publicId, 0, 10).isEmpty());
        verify(employeeRepository).findByPublicId(publicId);
    }

    @Test
    void leaveListResolvesEmployeeByPublicUuid() {
        UUID publicId = UUID.randomUUID();
        Employee employee = Employee.builder().build();
        when(employeeRepository.findByPublicId(publicId)).thenReturn(Optional.of(employee));
        when(leaveRepository.findByEmployee(eq(employee), any(Pageable.class)))
                .thenReturn(Page.empty());

        assertTrue(leaveService.getEmployeeLeavesByPublicId(publicId, 0, 10).isEmpty());
        verify(employeeRepository).findByPublicId(publicId);
    }

    @Test
    void payrollListResolvesEmployeeByPublicUuid() {
        UUID publicId = UUID.randomUUID();
        Employee employee = Employee.builder().build();
        when(employeeRepository.findByPublicId(publicId)).thenReturn(Optional.of(employee));
        when(payrollRepository.findByEmployee(eq(employee), any(Pageable.class)))
                .thenReturn(Page.empty());

        assertTrue(payrollService.getEmployeePayrolls(publicId, 0, 10).isEmpty());
        verify(employeeRepository).findByPublicId(publicId);
    }

    @Test
    void performanceListResolvesEmployeeByPublicUuid() {
        UUID publicId = UUID.randomUUID();
        Employee employee = Employee.builder().build();
        when(employeeRepository.findByPublicId(publicId)).thenReturn(Optional.of(employee));
        when(performanceRepository.findByEmployee(eq(employee), any(Pageable.class)))
                .thenReturn(Page.empty());

        assertTrue(performanceService.getEmployeeReviews(publicId, 0, 10).isEmpty());
        verify(employeeRepository).findByPublicId(publicId);
    }
}
