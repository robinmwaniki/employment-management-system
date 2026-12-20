package com.ems.payroll.unit;

import com.ems.payroll.service.PdfServiceImpl;
import com.ems.entity.Employee;
import com.ems.entity.Payroll;
import com.ems.repository.PayrollRepository;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PdfServiceImplTest {

    @Mock
    private PayrollRepository payrollRepository;

    @InjectMocks
    private PdfServiceImpl pdfService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(pdfService, "companyName", "Data Integrated");
    }

    @Test
    void generatedPayslipIsAReadablePdfWithCompanyBrandingAndLogo() throws Exception {
        Employee employee = org.mockito.Mockito.mock(Employee.class);
        Payroll payroll = org.mockito.Mockito.mock(Payroll.class);

        when(employee.getFirstName()).thenReturn("Jane");
        when(employee.getLastName()).thenReturn("Doe");
        when(employee.getEmail()).thenReturn("jane.doe@example.test");
        when(employee.getDepartment()).thenReturn(null);

        when(payroll.getId()).thenReturn(18L);
        when(payroll.getEmployee()).thenReturn(employee);
        when(payroll.getPayrollMonth()).thenReturn(YearMonth.of(2026, 11));
        when(payroll.getBasicSalary()).thenReturn(amount("50000.00"));
        when(payroll.getHouseAllowance()).thenReturn(amount("10000.00"));
        when(payroll.getTransportAllowance()).thenReturn(amount("5000.00"));
        when(payroll.getBonus()).thenReturn(amount("2500.00"));
        when(payroll.getGrossPay()).thenReturn(amount("67500.00"));
        when(payroll.getTax()).thenReturn(amount("6500.00"));
        when(payroll.getNssf()).thenReturn(amount("3600.00"));
        when(payroll.getShif()).thenReturn(amount("1800.00"));
        when(payroll.getHousingLevy()).thenReturn(amount("1012.50"));
        when(payroll.getPensionContribution()).thenReturn(amount("0.00"));
        when(payroll.getDeductions()).thenReturn(amount("500.00"));
        when(payroll.getNetSalary()).thenReturn(amount("54087.50"));
        when(payroll.getTaxablePay()).thenReturn(amount("67500.00"));
        when(payroll.getPersonalRelief()).thenReturn(amount("2400.00"));
        when(payroll.getInsuranceRelief()).thenReturn(amount("0.00"));
        when(payroll.getInsurancePremium()).thenReturn(amount("0.00"));
        when(payroll.getEmployerNssf()).thenReturn(amount("3600.00"));
        when(payroll.getEmployerHousingLevy()).thenReturn(amount("1012.50"));
        when(payrollRepository.findById(18L)).thenReturn(Optional.of(payroll));

        byte[] bytes = pdfService.generatePayslip(18L);

        assertTrue(bytes.length > 1_000, "The generated PDF should contain rendered content.");
        assertTrue(new String(bytes, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)
                .equals("%PDF-"), "The response must contain a real PDF file.");

        try (PdfDocument document = new PdfDocument(
                new PdfReader(new ByteArrayInputStream(bytes)))) {
            assertTrue(document.getNumberOfPages() >= 1);
            StringBuilder documentText = new StringBuilder();
            boolean logoEmbedded = false;
            for (int pageNumber = 1; pageNumber <= document.getNumberOfPages(); pageNumber++) {
                var page = document.getPage(pageNumber);
                documentText.append(PdfTextExtractor.getTextFromPage(page));
                var resources = page.getResources().getPdfObject()
                        .getAsDictionary(PdfName.XObject);
                logoEmbedded |= resources != null && resources.size() > 0;
            }

            String allPageText = documentText.toString();
            assertTrue(allPageText.contains("EMPLOYEE PAYSLIP"));
            assertTrue(allPageText.contains("Data Integrated"));
            assertTrue(allPageText.contains("Jane Doe"));
            assertTrue(allPageText.contains("2026-11"));
            assertTrue(allPageText.contains("54,087.50"));
            assertTrue(logoEmbedded, "The company logo must be embedded as a PDF XObject.");
        }
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}
