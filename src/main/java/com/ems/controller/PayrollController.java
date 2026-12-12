package com.ems.controller;

import com.ems.dto.request.PayrollRequest;
import com.ems.dto.response.PayrollResponse;
import com.ems.service.interfaces.PayrollService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payroll")
@RequiredArgsConstructor
public class PayrollController {

    private final PayrollService payrollService;

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.generate')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PayrollResponse generatePayroll(
            @Valid @RequestBody PayrollRequest request) {

        return payrollService.generatePayroll(request);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.read')")
    @GetMapping
    public Page<PayrollResponse> getAllPayroll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return payrollService.getAllPayrolls(page, size);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.read')")
    @GetMapping("/{id}")
    public PayrollResponse getPayroll(
            @PathVariable Long id) {

        return payrollService.getPayroll(id);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.manage')")
    @PutMapping("/{id}")
    public PayrollResponse updatePayroll(
            @PathVariable Long id,
            @Valid @RequestBody PayrollRequest request) {

        return payrollService.updatePayroll(id, request);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.manage')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePayroll(@PathVariable Long id) {

        payrollService.deletePayroll(id);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.read')")
    @GetMapping("/employee/{employeeId}")
    public List<PayrollResponse> getEmployeePayrolls(
            @PathVariable Long employeeId) {

        return payrollService.getEmployeePayrolls(employeeId);
    }

    @GetMapping("/employee/public/{employeePublicId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.read')")
    public Page<PayrollResponse> getEmployeePayrollsByPublicId(
            @PathVariable java.util.UUID employeePublicId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return payrollService.getEmployeePayrolls(employeePublicId, page, size);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.read')")
    @GetMapping("/public/{publicId}")
    public PayrollResponse getPayrollByPublicId(@PathVariable java.util.UUID publicId) {
        return payrollService.getPayrollByPublicId(publicId);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.manage')")
    @PutMapping("/public/{publicId}")
    public PayrollResponse updatePayrollByPublicId(
            @PathVariable java.util.UUID publicId,
            @Valid @RequestBody PayrollRequest request) {
        return payrollService.updatePayrollByPublicId(publicId, request);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('payroll.manage')")
    @DeleteMapping("/public/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePayrollByPublicId(@PathVariable java.util.UUID publicId) {
        payrollService.deletePayrollByPublicId(publicId);
    }

}
