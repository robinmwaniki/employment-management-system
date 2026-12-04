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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies PostgreSQL-backed attendance updates reject stale check-out writes.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AttendancePostgresOptimisticLockIntegrationTests {

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void staleConcurrentCheckOutCannotOverwriteTheFirstCommittedCheckOut() {
        Attendance attendance = createAttendance();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        Attendance firstSnapshot = transaction.execute(status ->
                attendanceRepository.findById(attendance.getId()).orElseThrow());
        Attendance staleSnapshot = transaction.execute(status ->
                attendanceRepository.findById(attendance.getId()).orElseThrow());

        LocalDateTime firstCheckOut = attendance.getAttendanceDate().atTime(17, 0);
        firstSnapshot.setCheckOutTime(firstCheckOut);
        firstSnapshot.setWorkingHours(Duration.ofHours(9));
        transaction.executeWithoutResult(status ->
                attendanceRepository.saveAndFlush(firstSnapshot));

        LocalDateTime staleCheckOut = attendance.getAttendanceDate().atTime(18, 0);
        staleSnapshot.setCheckOutTime(staleCheckOut);
        staleSnapshot.setWorkingHours(Duration.ofHours(10));

        assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                attendanceRepository.saveAndFlush(staleSnapshot)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        Attendance persisted = attendanceRepository.findById(attendance.getId())
                .orElseThrow();
        assertThat(persisted.getCheckOutTime()).isEqualTo(firstCheckOut);
        assertThat(persisted.getWorkingHours()).isEqualTo(Duration.ofHours(9));
        assertThat(persisted.getVersion()).isEqualTo(1L);
    }

    private Attendance createAttendance() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Attendance Lock " + suffix)
                .code("AL" + suffix)
                .build());

        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Test")
                .lastName("Attendance")
                .email("attendance-lock-" + suffix + "@example.test")
                .phoneNumber("+2547" + suffix.substring(0, 8))
                .salary(new BigDecimal("60000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());

        LocalDate date = LocalDate.now().minusDays(1);
        return attendanceRepository.saveAndFlush(Attendance.builder()
                .employee(employee)
                .attendanceDate(date)
                .checkInTime(date.atTime(8, 0))
                .late(false)
                .overtime(false)
                .build());
    }
}
