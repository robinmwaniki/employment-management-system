package com.ems.service.interfaces;

import java.util.UUID;

public interface PdfService {

    byte[] generatePayslip(Long payrollId);

    byte[] generatePayslip(UUID payrollPublicId);

    byte[] generateEmployeePayslip(Long payrollId);

    byte[] generateEmployeePayslip(UUID payrollPublicId);

}