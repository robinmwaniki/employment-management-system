package com.ems.service.interfaces;

import java.util.UUID;

public interface PdfService {

    byte[] generatePayslip(Long payrollId);

    byte[] generatePayslip(UUID payrollPublicId);

    byte[] generateEmployeePayslip(Long employeeId, Long payrollId);

    byte[] generateEmployeePayslip(Long employeeId, UUID payrollPublicId);

}