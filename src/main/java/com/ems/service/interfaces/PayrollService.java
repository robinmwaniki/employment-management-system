package com.ems.service.interfaces;

import com.ems.dto.request.PayrollRequest;
import com.ems.dto.response.PayrollResponse;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.UUID;

public interface PayrollService {

    PayrollResponse generatePayroll(PayrollRequest request);

    PayrollResponse getPayroll(Long id);

    List<PayrollResponse> getEmployeePayrolls(Long employeeId);

    Page<PayrollResponse> getAllPayrolls(int page,int size);

    Page<PayrollResponse> getEmployeePayrolls(Long employeeId, int page, int size);

    Page<PayrollResponse> getEmployeePayrolls(UUID employeePublicId, int page, int size);

    PayrollResponse updatePayroll(Long id, PayrollRequest request);
    PayrollResponse getEmployeePayroll(Long employeeId, Long payrollId);
    PayrollResponse getEmployeePayroll(Long employeeId, UUID payrollPublicId);
    void deletePayroll(Long id);

    PayrollResponse getPayrollByPublicId(UUID publicId);
    PayrollResponse updatePayrollByPublicId(UUID publicId, PayrollRequest request);
    void deletePayrollByPublicId(UUID publicId);

}
