package com.ems.service.impl;

import com.ems.entity.Payroll;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.PayrollRepository;
import com.ems.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ems.service.interfaces.PdfService;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.xobject.PdfFormXObject;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.svg.converter.SvgConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PdfServiceImpl implements PdfService {
    private static final Color INK = new DeviceRgb(35, 39, 72);
    private static final Color PURPLE = new DeviceRgb(100, 86, 220);
    private static final Color PURPLE_LIGHT = new DeviceRgb(241, 239, 255);
    private static final Color TEAL = new DeviceRgb(18, 153, 125);
    private static final Color TEAL_LIGHT = new DeviceRgb(231, 249, 244);
    private static final Color MUTED = new DeviceRgb(111, 116, 139);
    private static final Color LINE = new DeviceRgb(229, 231, 240);
    private static final Color WHITE = new DeviceRgb(255, 255, 255);

    private final PayrollRepository payrollRepository;
    private final UserRepository userRepository;

    @Value("${ems.company.name:Data Integrated}")
    private String companyName;

    @Override
    @PreAuthorize("hasAuthority('payroll.read')")
    public byte[] generatePayslip(UUID payrollPublicId) {
        Payroll payroll = payrollRepository.findByPublicId(payrollPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found."));
        return generatePayslip(payroll.getId());
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.self.read')")
    public byte[] generateEmployeePayslip(Long payrollId) {
        Payroll payroll = payrollRepository.findById(payrollId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found."));
        Long employeeId = resolveEmployeeId();
        if (!payroll.getEmployee().getId().equals(employeeId)) {
            throw new ResourceNotFoundException("Payroll does not belong to this employee.");
        }
        return generatePayslipDocument(payroll);
    }

    @Override
    @PreAuthorize("hasAuthority('payroll.self.read')")
    public byte[] generateEmployeePayslip(UUID payrollPublicId) {
        Payroll payroll = payrollRepository.findByPublicId(payrollPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll not found."));
        Long employeeId = resolveEmployeeId(username);
        if (!payroll.getEmployee().getId().equals(employeeId)) {
            throw new ResourceNotFoundException("Payroll does not belong to this employee.");
        }
        return generatePayslipDocument(payroll);
    }

    @PreAuthorize("hasAuthority('payroll.read')")
    public byte[] generatePayslip(Long payrollId) {
        Payroll payroll = payrollRepository.findById(payrollId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payroll not found with id: " + payrollId));
        return generatePayslipDocument(payroll);
    }

    private Long resolveEmployeeId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        return userRepository.findByUsername(username)
                .map(com.ems.entity.User::getEmployee)
                .map(com.ems.entity.Employee::getId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No employee profile is linked to this account."));
    }

    private byte[] generatePayslipDocument(Payroll payroll) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PdfDocument pdfDocument = new PdfDocument(new PdfWriter(output));
        Document document = new Document(pdfDocument);
        document.setMargins(34, 38, 38, 38);

        String employee = payroll.getEmployee().getFirstName()
                + " " + payroll.getEmployee().getLastName();
        String month = payroll.getPayrollMonth() == null
                ? "—"
                : payroll.getPayrollMonth().toString();

        Table banner = new Table(UnitValue.createPercentArray(new float[]{68, 32}))
                .useAllAvailableWidth();
        Cell brandCell = new Cell()
                .setBackgroundColor(WHITE)
                .setBorder(Border.NO_BORDER)
                .setPadding(8)
                .add(new Image(loadCompanyLogo(pdfDocument)).scaleToFit(190, 43))
                .add(new Paragraph("EMPLOYEE PAYSLIP")
                        .setFontColor(PURPLE)
                        .setFontSize(9));
        banner.addCell(brandCell);
        banner.addCell(new Cell()
                .setBackgroundColor(INK)
                .setBorder(Border.NO_BORDER)
                .setPadding(18)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph("PAY PERIOD")
                        .setFontColor(new DeviceRgb(190, 192, 215))
                        .setFontSize(8))
                .add(new Paragraph(month)
                        .setFontColor(WHITE)
                        .setFontSize(15)));
        document.add(banner).add(new Paragraph(" "));

        Table details = new Table(UnitValue.createPercentArray(new float[]{50, 50}))
                .useAllAvailableWidth();
        details.addCell(info("EMPLOYEE", employee));
        details.addCell(info("PAYROLL REFERENCE", "PS-" + payroll.getId()));
        details.addCell(info("DEPARTMENT", payroll.getEmployee().getDepartment() == null
                ? "—"
                : safe(payroll.getEmployee().getDepartment().getName())));
        details.addCell(info("EMAIL", safe(payroll.getEmployee().getEmail())));
        document.add(details).add(new Paragraph(" "));

        Table earnings = section("EARNINGS", PURPLE);
        amount(earnings, "Basic salary", payroll.getBasicSalary());
        amount(earnings, "House allowance", payroll.getHouseAllowance());
        amount(earnings, "Transport allowance", payroll.getTransportAllowance());
        amount(earnings, "Bonus", payroll.getBonus());
        BigDecimal gross = payroll.getGrossPay() == null
                ? sum(payroll.getBasicSalary(), payroll.getHouseAllowance(),
                        payroll.getTransportAllowance(), payroll.getBonus())
                : payroll.getGrossPay();
        total(earnings, "GROSS PAY", gross, PURPLE_LIGHT, INK);
        document.add(earnings).add(new Paragraph(" "));

        Table deductions = section("EMPLOYEE DEDUCTIONS", TEAL);
        amount(deductions, "PAYE (after applicable reliefs)", payroll.getTax());
        amount(deductions, "NSSF", payroll.getNssf());
        amount(deductions, "SHIF", payroll.getShif());
        amount(deductions, "Affordable Housing Levy", payroll.getHousingLevy());
        amount(deductions, "Employee pension contribution", payroll.getPensionContribution());
        amount(deductions, "Other deductions", payroll.getDeductions());
        BigDecimal deducted = sum(payroll.getTax(), payroll.getNssf(), payroll.getShif(),
                payroll.getHousingLevy(), payroll.getPensionContribution(), payroll.getDeductions());
        total(deductions, "TOTAL EMPLOYEE DEDUCTIONS", deducted, TEAL_LIGHT, INK);
        document.add(deductions).add(new Paragraph(" "));

        Table net = new Table(UnitValue.createPercentArray(new float[]{58, 42}))
                .useAllAvailableWidth();
        net.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setBackgroundColor(INK)
                .setPadding(15)
                .add(new Paragraph("NET PAY").setFontColor(WHITE).setFontSize(9))
                .add(new Paragraph("Amount payable to employee")
                        .setFontColor(new DeviceRgb(202, 204, 226))
                        .setFontSize(8)));
        net.addCell(new Cell()
                .setBorder(Border.NO_BORDER)
                .setBackgroundColor(TEAL)
                .setPadding(15)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph("KES " + money(payroll.getNetSalary()))
                        .setFontColor(WHITE)
                        .setFontSize(19)));
        document.add(net).add(new Paragraph(" "));

        Table notes = new Table(UnitValue.createPercentArray(new float[]{50, 50}))
                .useAllAvailableWidth();
        notes.addCell(note("TAXABLE PAY", payroll.getTaxablePay()));
        notes.addCell(note("PERSONAL RELIEF", payroll.getPersonalRelief()));
        notes.addCell(note("INSURANCE RELIEF", payroll.getInsuranceRelief()));
        notes.addCell(note("INSURANCE PREMIUM", payroll.getInsurancePremium()));
        notes.addCell(note("EMPLOYER NSSF (not deducted)", payroll.getEmployerNssf()));
        notes.addCell(note("EMPLOYER HOUSING LEVY (not deducted)",
                payroll.getEmployerHousingLevy()));
        document.add(notes).add(new Paragraph(" "));
        document.add(new Paragraph(
                "This payslip is a confidential payroll record. Statutory amounts are calculated "
                        + "using the rates applicable to the payroll period.")
                .setFontColor(MUTED)
                .setFontSize(8)
                .setTextAlignment(TextAlignment.CENTER));
        document.add(new Paragraph(safe(companyName) + "  •  Generated electronically")
                .setFontColor(MUTED)
                .setFontSize(8)
                .setTextAlignment(TextAlignment.CENTER));

        document.close();
        return output.toByteArray();
    }

    private static PdfFormXObject loadCompanyLogo(PdfDocument pdfDocument) {
        try (InputStream input = new ClassPathResource("data-integrated.svg").getInputStream()) {
            String svg = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            return SvgConverter.convertToXObject(svg, pdfDocument);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to load the Data Integrated logo for the payslip PDF.", exception);
        }
    }

    private static Table section(String title, Color accent) {
        Table table = new Table(UnitValue.createPercentArray(new float[]{68, 32}))
                .useAllAvailableWidth();
        table.addHeaderCell(new Cell(1, 2)
                .setBackgroundColor(accent)
                .setBorder(Border.NO_BORDER)
                .setPadding(9)
                .add(new Paragraph(title).setFontColor(WHITE).setFontSize(9)));
        return table;
    }

    private static void amount(Table table, String label, BigDecimal value) {
        table.addCell(new Cell()
                .setBorderBottom(new SolidBorder(LINE, .5f))
                .setPadding(8)
                .add(new Paragraph(label).setFontColor(INK).setFontSize(9)));
        table.addCell(new Cell()
                .setBorderBottom(new SolidBorder(LINE, .5f))
                .setPadding(8)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph("KES " + money(value)).setFontColor(INK).setFontSize(9)));
    }

    private static void total(Table table, String label, BigDecimal value, Color background, Color foreground) {
        table.addCell(new Cell()
                .setBackgroundColor(background)
                .setBorder(Border.NO_BORDER)
                .setPadding(9)
                .add(new Paragraph(label).setFontColor(foreground).setFontSize(8)));
        table.addCell(new Cell()
                .setBackgroundColor(background)
                .setBorder(Border.NO_BORDER)
                .setPadding(9)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph("KES " + money(value)).setFontColor(foreground).setFontSize(9)));
    }

    private static Cell info(String label, String value) {
        return new Cell()
                .setBorder(new SolidBorder(LINE, .6f))
                .setPadding(10)
                .add(new Paragraph(label).setFontColor(MUTED).setFontSize(7))
                .add(new Paragraph(value).setFontColor(INK).setFontSize(9));
    }

    private static Cell note(String label, BigDecimal value) {
        return new Cell()
                .setBorder(new SolidBorder(LINE, .5f))
                .setPadding(8)
                .add(new Paragraph(label).setFontColor(MUTED).setFontSize(7))
                .add(new Paragraph("KES " + money(value)).setFontColor(INK).setFontSize(9));
    }

    private static BigDecimal sum(BigDecimal... values) {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal value : values) {
            if (value != null) {
                total = total.add(value);
            }
        }
        return total;
    }

    private static String money(BigDecimal value) {
        NumberFormat formatter = NumberFormat.getNumberInstance(Locale.US);
        formatter.setMinimumFractionDigits(2);
        formatter.setMaximumFractionDigits(2);
        return formatter.format(value == null ? BigDecimal.ZERO : value);
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
