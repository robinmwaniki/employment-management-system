package com.ems.attendance.integration.persistence;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.Attendance;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.repository.AttendanceRepository;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies PostgreSQL enforces attendance uniqueness at the persistence
 * boundary, independently of the application's pre-insert duplicate check.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AttendancePostgresIntegrityIntegrationTests {

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Test
    void attendanceIsUniquePerEmployeeAndCalendarDateButNotAcrossEmployees() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Attendance Integrity " + suffix)
                .code("AI" + suffix)
                .build());

        Employee firstEmployee = createEmployee(department, "first-" + suffix);
        Employee secondEmployee = createEmployee(department, "second-" + suffix);
        LocalDate date = LocalDate.now();

        attendanceRepository.saveAndFlush(attendance(firstEmployee, date));
        attendanceRepository.saveAndFlush(attendance(secondEmployee, date));

        assertThatThrownBy(() ->
                attendanceRepository.saveAndFlush(attendance(firstEmployee, date)))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Each repository operation owns its transaction. The rejected insert
        // therefore cannot poison the reads that verify both original rows.
        assertThat(attendanceRepository.findByEmployeeAndAttendanceDate(firstEmployee, date))
                .isPresent();
        assertThat(attendanceRepository.findByEmployeeAndAttendanceDate(secondEmployee, date))
                .isPresent();
    }

    private Employee createEmployee(Department department, String emailPrefix) {
        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Test")
                .lastName("Attendance")
                .email(emailPrefix + "@example.test")
                .phoneNumber("+2547" + UUID.randomUUID().toString()
                        .replace("-", "").substring(0, 8))
                .salary(new BigDecimal("50000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());
    }

    private Attendance attendance(Employee employee, LocalDate date) {
        return Attendance.builder()
                .employee(employee)
                .attendanceDate(date)
                .checkInTime(date.atTime(8, 0))
                .late(false)
                .overtime(false)
                .build();
    }
}
