package com.ems.repository;

import com.ems.entity.Employee;
import com.ems.entity.Payroll;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import java.util.UUID;

public interface PayrollRepository extends JpaRepository<Payroll, Long> {

    Optional<Payroll> findByPublicId(UUID publicId);
    List<Payroll> findByEmployee(Employee employee);
    Page<Payroll> findByEmployee(Employee employee, Pageable pageable);
    Optional<Payroll> findByEmployeeAndPayrollMonth(Employee employee, YearMonth payrollMonth);
    List<Payroll> findByPayrollMonth(YearMonth payrollMonth);
}
