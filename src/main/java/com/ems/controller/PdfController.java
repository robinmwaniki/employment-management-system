package com.ems.controller;

import com.ems.service.interfaces.PdfService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/payslips")
@RequiredArgsConstructor
public class PdfController {
    private final PdfService pdfService;

    @PreAuthorize("hasAuthority('payroll.read')")
    @GetMapping("/{payrollId}")
    public ResponseEntity<byte[]> downloadPayslip(@PathVariable Long payrollId) {
        return payslipResponse(pdfService.generatePayslip(payrollId), "Payslip-" + payrollId + ".pdf");
    }

    @PreAuthorize("hasAuthority('payroll.read')")
    @GetMapping("/public/{payrollPublicId}")
    public ResponseEntity<byte[]> downloadPayslipByPublicId(@PathVariable UUID payrollPublicId) {
        return payslipResponse(pdfService.generatePayslip(payrollPublicId),
                "Payslip-" + payrollPublicId + ".pdf");
    }

    private ResponseEntity<byte[]> payslipResponse(byte[] pdf, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}
