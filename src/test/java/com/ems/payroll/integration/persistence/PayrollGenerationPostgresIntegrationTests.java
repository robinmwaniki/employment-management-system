package com.ems.payroll.integration.persistence;

import com.ems.TestcontainersConfiguration;

import com.ems.dto.request.PayrollRequest;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.entity.Payroll;
import com.ems.repository.DepartmentRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PayrollRepository;
import com.ems.service.impl.PayrollServiceImpl;
import com.ems.service.interfaces.EmailService;
import com.ems.service.interfaces.SystemLogService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PayrollGenerationPostgresIntegrationTests {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PayrollRepository payrollRepository;

    @Autowired
    private PayrollServiceImpl payrollService;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void authenticatePayrollGenerator() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "payroll-generation-test", "not-used",
                        List.of(new SimpleGrantedAuthority("payroll.generate"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private SystemLogService systemLogService;

    @Test
    @Transactional
    void generatesAndPersistsCalculatedPayrollThroughServiceAndRejectsDuplicateMonth() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .name("Payroll Generation " + suffix)
                .code("PG" + suffix)
                .build());
        Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                .firstName("Payroll")
                .lastName("Generation")
                .email("payroll-generation-" + suffix + "@example.test")
                .phoneNumber("+2547" + suffix.substring(0, 8))
                .salary(new BigDecimal("50000.00"))
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .build());

        PayrollRequest request = new PayrollRequest();
        request.setEmployeeId(employee.getId());
        request.setPayrollMonth(YearMonth.of(2026, 2));
        request.setHouseAllowance(new BigDecimal("5000.00"));
        request.setTransportAllowance(new BigDecimal("2000.00"));
        request.setBonus(new BigDecimal("10000.00"));
        request.setDeductions(new BigDecimal("500.00"));
        request.setPensionContribution(new BigDecimal("1000.00"));
        request.setInsurancePremium(new BigDecimal("2000.00"));
        request.setResidentTaxpayer(true);

        payrollService.generatePayroll(request);
        entityManager.flush();
        entityManager.clear();

        Payroll persisted = payrollRepository.findByEmployeeAndPayrollMonth(
                employeeRepository.findById(employee.getId()).orElseThrow(),
                YearMonth.of(2026, 2)).orElseThrow();

        assertThat(persisted.getBasicSalary()).isEqualByComparingTo("50000.00");
        assertThat(persisted.getHouseAllowance()).isEqualByComparingTo("5000.00");
        assertThat(persisted.getTransportAllowance()).isEqualByComparingTo("2000.00");
        assertThat(persisted.getBonus()).isEqualByComparingTo("10000.00");
        assertThat(persisted.getGrossPay()).isEqualByComparingTo("67000.00");
        assertThat(persisted.getNssf()).isEqualByComparingTo("3420.00");
        assertThat(persisted.getShif()).isEqualByComparingTo("1567.50");
        assertThat(persisted.getHousingLevy()).isEqualByComparingTo("855.00");
        assertThat(persisted.getPensionContribution()).isEqualByComparingTo("1000.00");
        assertThat(persisted.getInsurancePremium()).isEqualByComparingTo("2000.00");
        assertThat(persisted.getPersonalRelief()).isEqualByComparingTo("2400.00");
        assertThat(persisted.getInsuranceRelief()).isEqualByComparingTo("300.00");
        assertThat(persisted.getDeductions()).isEqualByComparingTo("500.00");
        assertThat(persisted.getNetSalary()).isEqualByComparingTo(
                persisted.getGrossPay()
                        .subtract(persisted.getNssf())
                        .subtract(persisted.getShif())
                        .subtract(persisted.getHousingLevy())
                        .subtract(persisted.getPensionContribution())
                        .subtract(persisted.getTax())
                        .subtract(persisted.getDeductions()));

        assertThatThrownBy(() -> payrollService.generatePayroll(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already been generated");

        verify(systemLogService).saveLog(
                eq("HR Admin"), eq("ADMIN"), eq("GENERATE PAYROLL"), contains("Payroll Generation"));
        verify(emailService).sendEmail(
                eq(employee.getEmail()), eq("Payroll Generated"), contains("Net Salary"));
        assertThat(payrollRepository.findByEmployee(
                employeeRepository.findById(employee.getId()).orElseThrow())).hasSize(1);
    }
}
