package com.ems.payroll.integration.persistence;

import com.ems.TestcontainersConfiguration;

import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Payroll;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PayrollRepository;
import com.ems.payroll.service.KenyanPayrollCalculator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies calculated Kenyan payroll values persist as an immutable monthly
 * snapshot in PostgreSQL, independently of later employee salary changes.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PayrollPostgresSnapshotIntegrationTests {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private KenyanPayrollCalculator payrollCalculator;

    @Test
    @Transactional
    void payrollCalculationAndYearMonthPersistAsEmployeeSnapshot() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Payroll Snapshot " + suffix)
                .code("PS" + suffix)
                .build());
        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Payroll")
                .lastName("Snapshot")
                .email("payroll-snapshot-" + suffix + "@example.test")
                .phoneNumber("+2547" + suffix.substring(0, 8))
                .salary(new BigDecimal("50000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());

        YearMonth month = YearMonth.of(2026, 2);
        KenyanPayrollCalculator.Result calculation = payrollCalculator.calculate(
                month,
                employee.getSalary(),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                true);

        Payroll saved = payrollRepository.saveAndFlush(Payroll.builder()
                .employee(employee)
                .payrollMonth(month)
                .basicSalary(employee.getSalary())
                .houseAllowance(BigDecimal.ZERO.setScale(2))
                .transportAllowance(BigDecimal.ZERO.setScale(2))
                .bonus(BigDecimal.ZERO.setScale(2))
                .deductions(calculation.otherDeductions())
                .tax(calculation.paye())
                .netSalary(calculation.net())
                .grossPay(calculation.gross())
                .taxablePay(calculation.taxable())
                .nssf(calculation.nssf())
                .shif(calculation.shif())
                .housingLevy(calculation.housing())
                .employerNssf(calculation.employerNssf())
                .employerHousingLevy(calculation.employerHousing())
                .pensionContribution(calculation.pension())
                .personalRelief(calculation.personalRelief())
                .insuranceRelief(calculation.insuranceRelief())
                .insurancePremium(BigDecimal.ZERO.setScale(2))
                .residentTaxpayer(true)
                .build());

        employee.setSalary(new BigDecimal("80000.00"));
        employeeRepository.saveAndFlush(employee);

        Payroll persisted = payrollRepository.findById(saved.getId()).orElseThrow();

        assertThat(persisted.getEmployee().getId()).isEqualTo(employee.getId());
        assertThat(persisted.getEmployee().getDepartment().getId()).isEqualTo(department.getId());
        assertThat(persisted.getPayrollMonth()).isEqualTo(month);
        assertThat(persisted.getBasicSalary()).isEqualByComparingTo("50000.00");
        assertThat(persisted.getGrossPay()).isEqualByComparingTo("50000.00");
        assertThat(persisted.getNssf()).isEqualByComparingTo("3000.00");
        assertThat(persisted.getShif()).isEqualByComparingTo("1375.00");
        assertThat(persisted.getHousingLevy()).isEqualByComparingTo("750.00");
        assertThat(persisted.getTaxablePay()).isEqualByComparingTo("44875.00");
        assertThat(persisted.getTax()).isEqualByComparingTo("5845.85");
        assertThat(persisted.getNetSalary()).isEqualByComparingTo("39029.15");
        assertThat(persisted.getVersion()).isZero();
    }
}
