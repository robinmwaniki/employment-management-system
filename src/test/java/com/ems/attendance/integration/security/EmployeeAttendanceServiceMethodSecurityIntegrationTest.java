package com.ems.attendance.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AttendanceRequest;
import com.ems.dto.request.ProfileUpdateRequest;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.AttendanceService;
import com.ems.service.interfaces.EmployeeService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies employee and attendance authorization cannot be bypassed by calling
 * application services directly instead of going through their controllers.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EmployeeAttendanceServiceMethodSecurityIntegrationTest {

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private AttendanceService attendanceService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void employeeServiceEnforcesReadCreateUpdateDeleteAndSelfServicePermissions() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> employeeService.getAllEmployees(0, 10));

        authenticate("employee-reader", "employee.read");
        assertThat(employeeService.getAllEmployees(0, 10)).isNotNull();
        assertThrows(AccessDeniedException.class,
                () -> employeeService.createEmployee(null));
        assertThrows(AccessDeniedException.class,
                () -> employeeService.updateEmployee(Long.MAX_VALUE, null));
        assertThrows(AccessDeniedException.class,
                () -> employeeService.deleteEmployee(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> employeeService.updateOwnProfile(Long.MAX_VALUE, null));

        authenticate("employee-self-reader", "employee.self.read");
        assertThrows(ResourceNotFoundException.class,
                () -> employeeService.getEmployeeById(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> employeeService.getEmployeeByPublicId(java.util.UUID.randomUUID()));

        authenticate("employee-self-editor", "employee.self.update");
        assertThrows(ResourceNotFoundException.class,
                () -> employeeService.updateOwnProfile(Long.MAX_VALUE, new ProfileUpdateRequest()));
        assertThrows(AccessDeniedException.class,
                () -> employeeService.updateEmployee(Long.MAX_VALUE, null));
    }

    @Test
    void attendanceServiceEnforcesAdministrativeAndSelfServicePermissions() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> attendanceService.getAllAttendance(0, 10));

        authenticate("attendance-reader", "attendance.read");
        assertThat(attendanceService.getAllAttendance(0, 10)).isNotNull();
        assertThrows(AccessDeniedException.class,
                () -> attendanceService.getEmployeeAttendance(Long.MAX_VALUE, 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> attendanceService.checkIn(new AttendanceRequest()));
        assertThrows(AccessDeniedException.class,
                () -> attendanceService.checkOut(Long.MAX_VALUE));

        authenticate("attendance-self-reader", "attendance.self.read");
        assertThrows(ResourceNotFoundException.class,
                () -> attendanceService.getEmployeeAttendance(Long.MAX_VALUE, 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> attendanceService.getAllAttendance(0, 10));

        authenticate("attendance-self-checkin", "attendance.self.check-in");
        assertThrows(IllegalArgumentException.class,
                () -> attendanceService.checkIn(new AttendanceRequest()));
        assertThrows(AccessDeniedException.class,
                () -> attendanceService.checkOut(Long.MAX_VALUE));

        authenticate("attendance-self-checkout", "attendance.self.check-out");
        assertThrows(ResourceNotFoundException.class,
                () -> attendanceService.checkOut(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> attendanceService.getAllAttendance(0, 10));

        authenticate("attendance-manager", "attendance.manage");
        assertThrows(IllegalArgumentException.class,
                () -> attendanceService.checkIn(new AttendanceRequest()));
    }

    private void authenticate(String username, String permission) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
                                new SimpleGrantedAuthority(permission))));
    }
}
