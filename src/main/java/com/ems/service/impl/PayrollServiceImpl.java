package com.ems.service.impl;

import com.ems.dto.request.PayrollRequest;
import com.ems.dto.response.PayrollResponse;
import com.ems.entity.Employee;
import com.ems.entity.Payroll;
import com.ems.entity.User;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.PayrollMapper;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PayrollRepository;
import com.ems.repository.UserRepository;
import com.ems.service.interfaces.EmailService;
import com.ems.service.interfaces.PayrollService;
import com.ems.payroll.service.KenyanPayrollCalculator;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
    @Transactional
public class PayrollServiceImpl implements PayrollService {

    private final PayrollRepository payrollRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final SystemLogService systemLogService;
    private final EmailService emailService;
    private final KenyanPayrollCalculator payrollCalculator;

    @Override
    @PreAuthorize("hasAuthority('payroll.generate')")
    public PayrollResponse generatePayroll(PayrollRequest request) {

        Employee employee = resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        payrollRepository.findByEmployeeAndPayrollMonth(
                        employee,
                        request.getPayrollMonth())
                .ifPresent(p -> {
                    throw new IllegalArgumentException(
                            "Payroll has already been generated for this employee and month.");
                });

        BigDecimal basicSalary = employee.getSalary();

        KenyanPayrollCalculator.Result calculation = calculate(request, basicSalary);
        BigDecimal netSalary = calculation.net();

        Payroll payroll = Payroll.builder()
                .employee(employee)
                .payrollMonth(request.getPayrollMonth())
                .basicSalary(basicSalary)
                .houseAllowance(request.getHouseAllowance())
                .transportAllowance(request.getTransportAllowance())
                .bonus(request.getBonus())
                .deductions(calculation.otherDeductions())
                .tax(calculation.paye()).netSalary(netSalary)
                .grossPay(calculation.gross()).taxablePay(calculation.taxable())
                .nssf(calculation.nssf()).shif(calculation.shif()).housingLevy(calculation.housing())
                .employerNssf(calculation.employerNssf()).employerHousingLevy(calculation.employerHousing())
                .pensionContribution(calculation.pension()).personalRelief(calculation.personalRelief())
                .insuranceRelief(calculation.insuranceRelief()).insurancePremium(request.getInsurancePremium())
                .residentTaxpayer(request.isResidentTaxpayer())
                .build();

        Payroll savedPayroll = payrollRepository.saveAndFlush(payroll);

        systemLogService.saveLog(
                "HR Admin",
                "ADMIN",
                "GENERATE PAYROLL",
                "Generated payroll for "
                        + employee.getFirstName()
                        + " "
                        + employee.getLastName());

        emailService.sendEmail(
                employee.getEmail(),
                "Payroll Generated",
                "Dear "
                        + employee.getFirstName()
                        + ",\n\n"
                        + "Your payroll for "
                        + request.getPayrollMonth()
                        + " has been generated.\n\n"
                        + "Net Salary: "
                        + netSalary);

        return PayrollMapper.toResponse(savedPayroll);
    }

    private KenyanPayrollCalculator.Result calculate(PayrollRequest request, BigDecimal basicSalary) {
        return payrollCalculator.calculate(request.getPayrollMonth(), basicSalary,
                request.getHouseAllowance(), request.getTransportAllowance(), request.getBonus(),
                request.getDeductions(), request.getPensionContribution(), request.getInsurancePremium(),
                request.isResidentTaxpayer());
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.read')")
    public PayrollResponse getPayroll(Long id) {

        Payroll payroll = payrollRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payroll not found with id: " + id));

        return PayrollMapper.toResponse(payroll);
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.read')")
    public List<PayrollResponse> getEmployeePayrolls(Long employeeId) {

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee not found with id: " + employeeId));

        return payrollRepository.findByEmployee(employee)
                .stream()
                .map(PayrollMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.read')")
    public Page<PayrollResponse> getAllPayrolls(int page, int size) {

        Pageable pageable = PageRequest.of(page, size);

        return payrollRepository.findAll(pageable)
                .map(PayrollMapper::toResponse);
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.manage')")
    public PayrollResponse updatePayroll(Long id, PayrollRequest request) {

        Payroll payroll = payrollRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payroll not found"));

        Employee employee = resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        BigDecimal basicSalary = employee.getSalary();

        payroll.setEmployee(employee);
        payroll.setPayrollMonth(request.getPayrollMonth());
        payroll.setBasicSalary(basicSalary);
        payroll.setHouseAllowance(request.getHouseAllowance());
        payroll.setTransportAllowance(request.getTransportAllowance());
        payroll.setBonus(request.getBonus());
        KenyanPayrollCalculator.Result calculation = calculate(request, basicSalary);
        payroll.setDeductions(calculation.otherDeductions());
        payroll.setTax(calculation.paye());
        payroll.setNetSalary(calculation.net());
        payroll.setGrossPay(calculation.gross());
        payroll.setTaxablePay(calculation.taxable());
        payroll.setNssf(calculation.nssf());
        payroll.setShif(calculation.shif());
        payroll.setHousingLevy(calculation.housing());
        payroll.setEmployerNssf(calculation.employerNssf());
        payroll.setEmployerHousingLevy(calculation.employerHousing());
        payroll.setPensionContribution(calculation.pension());
        payroll.setPersonalRelief(calculation.personalRelief());
        payroll.setInsuranceRelief(calculation.insuranceRelief());
        payroll.setInsurancePremium(request.getInsurancePremium());
        payroll.setResidentTaxpayer(request.isResidentTaxpayer());
        BigDecimal netSalary = calculation.net();

        Payroll updatedPayroll = payrollRepository.saveAndFlush(payroll);

        systemLogService.saveLog(
                "HR Admin",
                "ADMIN",
                "UPDATE PAYROLL",
                "Updated payroll for "
                        + employee.getFirstName()
                        + " "
                        + employee.getLastName());

        emailService.sendEmail(
                employee.getEmail(),
                "Payroll Updated",
                "Dear "
                        + employee.getFirstName()
                        + ",\n\n"
                        + "Your payroll has been updated.\n\n"
                        + "New Net Salary: "
                        + netSalary);

        return PayrollMapper.toResponse(updatedPayroll);
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.manage')")
    public void deletePayroll(Long id) {

        Payroll payroll = payrollRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payroll not found"));

        systemLogService.saveLog(
                "HR Admin",
                "ADMIN",
                "DELETE PAYROLL",
                "Deleted payroll for "
                        + payroll.getEmployee().getFirstName()
                        + " "
                        + payroll.getEmployee().getLastName());

        payrollRepository.delete(payroll);
        // Force the version-checked delete before notifying the employee.
        payrollRepository.flush();

        emailService.sendEmail(
                payroll.getEmployee().getEmail(),
                "Payroll Deleted",
                "Dear "
                        + payroll.getEmployee().getFirstName()
                        + ",\n\n"
                        + "Your payroll record for "
                        + payroll.getPayrollMonth()
                        + " has been removed by HR.");
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.self.read')")
    public PayrollResponse getEmployeePayroll(Long employeeId, Long payrollId) {

        Employee employee = currentEmployee();

        Payroll payroll = payrollRepository.findById(payrollId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payroll not found with id: " + payrollId));

        if (!payroll.getEmployee().getId().equals(employee.getId())) {
            throw new ResourceNotFoundException(
                    "Payroll does not belong to this employee.");
        }

        return PayrollMapper.toResponse(payroll);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('payroll.self.read')")
    public PayrollResponse getEmployeePayroll(Long employeeId, UUID payrollPublicId) {
        Employee employee = currentEmployee();
        Payroll payroll = findPayrollByPublicId(payrollPublicId);
        if (!payroll.getEmployee().getId().equals(employee.getId())) {
            throw new ResourceNotFoundException("Payroll does not belong to this employee.");
        }
        return PayrollMapper.toResponse(payroll);
    }

    @Override
@Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('payroll.self.read')")
public Page<PayrollResponse> getEmployeePayrolls(
        Long employeeId,
        int page,
        int size) {

    Employee employee = currentEmployee();

    Pageable pageable = PageRequest.of(page, size);

    return payrollRepository.findByEmployee(employee, pageable)
            .map(PayrollMapper::toResponse);
}



    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('payroll.read')")
    public Page<PayrollResponse> getEmployeePayrolls(
            UUID employeePublicId, int page, int size) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
        Pageable pageable = PageRequest.of(page, size);
        return payrollRepository.findByEmployee(employee, pageable)
                .map(PayrollMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('payroll.read')")
    public PayrollResponse getPayrollByPublicId(java.util.UUID publicId) {
        Payroll payroll = findPayrollByPublicId(publicId);
        return PayrollMapper.toResponse(payroll);
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.manage')")
    public PayrollResponse updatePayrollByPublicId(java.util.UUID publicId, PayrollRequest request) {
        return updatePayroll(findPayrollByPublicId(publicId).getId(), request);
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.manage')")
    public void deletePayrollByPublicId(java.util.UUID publicId) {
        deletePayroll(findPayrollByPublicId(publicId).getId());
    }

    private Payroll findPayrollByPublicId(java.util.UUID publicId) {
        return payrollRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payroll not found with public id: " + publicId));
    }

    /** Employee payroll access is scoped to the authenticated account, never a request ID. */
    private Employee currentEmployee() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getEmployee() == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        return user.getEmployee();
    }

    private Employee resolveEmployee(Long employeeId, UUID employeePublicId) {
        if (employeeId != null && employeePublicId != null) {
            throw new IllegalArgumentException("Provide either employeeId or employeePublicId, not both.");
        }
        if (employeeId == null && employeePublicId == null) {
            throw new IllegalArgumentException("An employee identifier is required.");
        }
        if (employeeId != null) {
            return employeeRepository.findById(employeeId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Employee not found with id: " + employeeId));
        }
        return employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
    }

}
