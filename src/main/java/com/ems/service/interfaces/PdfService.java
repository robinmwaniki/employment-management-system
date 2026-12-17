package com.ems.service.interfaces;

import java.util.UUID;

public interface PdfService {

    byte[] generatePayslip(Long payrollId);

    byte[] generatePayslip(UUID payrollPublicId);

    byte[] generateEmployeePayslip(String username, Long payrollId);

    byte[] generateEmployeePayslip(String username, UUID payrollPublicId);

}