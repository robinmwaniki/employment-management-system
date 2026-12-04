package com.ems.payroll.integration.persistence;

import com.ems.TestcontainersConfiguration;

import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Payroll;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PayrollRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies PostgreSQL rejects stale concurrent edits to a payroll snapshot.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PayrollPostgresOptimisticLockIntegrationTests {

    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void stalePayrollUpdateCannotOverwriteFirstCommittedChange() {
        Payroll payroll = createPayroll();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        Payroll firstSnapshot = transaction.execute(status ->
                payrollRepository.findById(payroll.getId()).orElseThrow());
        Payroll staleSnapshot = transaction.execute(status ->
                payrollRepository.findById(payroll.getId()).orElseThrow());

        firstSnapshot.setNetSalary(new BigDecimal("42000.00"));
        transaction.executeWithoutResult(status ->
                payrollRepository.saveAndFlush(firstSnapshot));

        staleSnapshot.setNetSalary(new BigDecimal("39000.00"));
        assertThatThrownBy(() -> transaction.executeWithoutResult(status ->
                payrollRepository.saveAndFlush(staleSnapshot)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        Payroll persisted = payrollRepository.findById(payroll.getId()).orElseThrow();
        assertThat(persisted.getNetSalary()).isEqualByComparingTo("42000.00");
        assertThat(persisted.getVersion()).isEqualTo(1L);
    }

    private Payroll createPayroll() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Payroll Lock " + suffix)
                .code("PL" + suffix)
                .build());
        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Payroll")
                .lastName("Lock")
                .email("payroll-lock-" + suffix + "@example.test")
                .phoneNumber("+2547" + suffix.substring(0, 8))
                .salary(new BigDecimal("50000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());

        return payrollRepository.saveAndFlush(Payroll.builder()
                .employee(employee)
                .payrollMonth(YearMonth.of(2026, 2))
                .basicSalary(new BigDecimal("50000.00"))
                .houseAllowance(BigDecimal.ZERO.setScale(2))
                .transportAllowance(BigDecimal.ZERO.setScale(2))
                .bonus(BigDecimal.ZERO.setScale(2))
                .deductions(BigDecimal.ZERO.setScale(2))
                .tax(BigDecimal.ZERO.setScale(2))
                .netSalary(new BigDecimal("40000.00"))
                .grossPay(new BigDecimal("50000.00"))
                .taxablePay(new BigDecimal("50000.00"))
                .nssf(new BigDecimal("3000.00"))
                .shif(new BigDecimal("1375.00"))
                .housingLevy(new BigDecimal("750.00"))
                .employerNssf(new BigDecimal("3000.00"))
                .employerHousingLevy(new BigDecimal("750.00"))
                .pensionContribution(BigDecimal.ZERO.setScale(2))
                .personalRelief(new BigDecimal("2400.00"))
                .insuranceRelief(BigDecimal.ZERO.setScale(2))
                .insurancePremium(BigDecimal.ZERO.setScale(2))
                .residentTaxpayer(true)
                .build());
    }
}
