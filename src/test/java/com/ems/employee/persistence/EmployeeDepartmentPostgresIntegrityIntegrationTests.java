package com.ems.employee.persistence;

import com.ems.TestcontainersConfiguration;
import com.ems.department.repository.DepartmentRepository;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.repository.EmployeeRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies employee-to-department referential integrity against PostgreSQL.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EmployeeDepartmentPostgresIntegrityIntegrationTests {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void employeeDepartmentRelationshipSurvivesDatabaseReload() {
        Department department = createDepartment();
        Employee employee = createEmployee(department);

        entityManager.flush();
        Long employeeId = employee.getId();
        Long departmentId = department.getId();
        entityManager.clear();

        Employee persisted = employeeRepository.findById(employeeId).orElseThrow();

        assertThat(persisted.getDepartment().getId()).isEqualTo(departmentId);
        assertThat(persisted.getDepartment().getName()).isEqualTo(department.getName());
    }

    @Test
    void departmentWithEmployeesCannotBeDeleted() {
        Department department = createDepartment();
        Employee employee = createEmployee(department);
        Long departmentId = department.getId();
        Long employeeId = employee.getId();

        assertThatThrownBy(() -> departmentRepository.deleteById(departmentId))
                .isInstanceOf(DataIntegrityViolationException.class);

        Employee persisted = employeeRepository.findById(employeeId).orElseThrow();
        assertThat(persisted.getDepartment().getId()).isEqualTo(departmentId);
    }

    private Department createDepartment() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return departmentRepository.saveAndFlush(Department.builder()
                .name("Referential Integrity " + suffix)
                .code("RI" + suffix)
                .build());
    }

    private Employee createEmployee(Department department) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Integrity")
                .lastName("Employee")
                .email("integrity-" + suffix + "@example.test")
                .phoneNumber("+2547" + suffix.substring(0, 8))
                .salary(new BigDecimal("65000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());
    }
}
