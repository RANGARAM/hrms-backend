package com.hrms.backend.payroll.serviceImpl;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;

import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;

import com.hrms.backend.identity.entity.User;
import com.hrms.backend.identity.service.AuthorizationService;
import com.hrms.backend.identity.service.UserManagementService;

import com.hrms.backend.payroll.entity.PayrollRecord;
import com.hrms.backend.payroll.enums.PayrollStatus;
import com.hrms.backend.payroll.repository.PayrollRecordRepository;
import com.hrms.backend.payroll.service.PayslipService;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class PayslipServiceImpl implements PayslipService {

    private static final float LEFT_MARGIN = 48;

    private static final float RIGHT_MARGIN = 547;

    private static final float ROW_HEIGHT = 23;

    private final PayrollRecordRepository payrollRecordRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final String companyName;

    private final ZoneId attendanceZone;

    public PayslipServiceImpl(
            PayrollRecordRepository payrollRecordRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,

            @Value("${hrms.payroll.company-name:StringStack}")
            String companyName,

            @Value("${hrms.attendance.time-zone:Asia/Kolkata}")
            String timeZone) {

        this.payrollRecordRepository = payrollRecordRepository;
        this.authorizationService = authorizationService;
        this.userManagementService = userManagementService;
        this.companyName = companyName;
        this.attendanceZone = ZoneId.of(timeZone);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateMyPayslip(
            Integer payrollId) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_SELF"
        );

        if (payrollId == null || payrollId <= 0) {

            throw new InvalidRequestException(
                    "A valid payroll ID is required."
            );
        }

        Employee employee = requireCurrentEmployee();

        PayrollRecord payroll = payrollRecordRepository
                .findById(payrollId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payroll record was not found."
                        )
                );

        // Verify payroll ownership

        if (!employee.getEmployeeId()
                .equals(payroll.getEmployeeId())) {

            throw new ResourceNotFoundException(
                    "Payroll record was not found."
            );
        }

        // Allow only finalized payroll

        if (payroll.getStatus() != PayrollStatus.PROCESSED

                && payroll.getStatus() != PayrollStatus.PAID) {

            throw new ResourceConflictException(
                    "Payslip is available only for "
                            + "processed or paid payroll."
            );
        }

        return generatePdf(
                employee,
                payroll
        );
    }

    private byte[] generatePdf(
            Employee employee,
            PayrollRecord payroll) {

        try (
                PDDocument document = new PDDocument();

                ByteArrayOutputStream outputStream =
                        new ByteArrayOutputStream()
        ) {

            PDPage page = new PDPage(
                    PDRectangle.A4
            );

            document.addPage(page);

            PDFont regularFont = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA
            );

            PDFont boldFont = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD
            );

            String payrollMonth =
                    payroll.getPayrollMonth()
                            .format(
                                    DateTimeFormatter.ofPattern(
                                            "MMMM yyyy",
                                            Locale.ENGLISH
                                    )
                            );

            String employeeName =
                    employee.getFirstName()
                            + " "
                            + employee.getLastName();

            try (
                    PDPageContentStream content =
                            new PDPageContentStream(
                                    document,
                                    page
                            )
            ) {

                float y = 790;

                // Company information

                y = drawWrappedText(
                        content,
                        boldFont,
                        22,
                        LEFT_MARGIN,
                        y,
                        companyName
                );

                y -= 5;

                drawText(
                        content,
                        boldFont,
                        16,
                        LEFT_MARGIN,
                        y,
                        "Salary Payslip - " + payrollMonth
                );

                y -= 18;

                drawLine(content, y);

                y -= 25;

                // Employee information

                y = drawWrappedText(
                        content,
                        regularFont,
                        11,
                        LEFT_MARGIN,
                        y,
                        "Employee Name: " + employeeName
                );

                drawText(
                        content,
                        regularFont,
                        11,
                        LEFT_MARGIN,
                        y,
                        "Employee Code: "
                                + employee.getEmployeeCode()
                );

                y -= ROW_HEIGHT;

                drawText(
                        content,
                        regularFont,
                        11,
                        LEFT_MARGIN,
                        y,
                        "Payroll ID: "
                                + payroll.getPayrollId()
                );

                y -= ROW_HEIGHT;

                drawText(
                        content,
                        regularFont,
                        11,
                        LEFT_MARGIN,
                        y,
                        "Payroll Status: "
                                + payroll.getStatus().name()
                );

                y -= ROW_HEIGHT;

                drawLine(content, y);

                y -= 25;

                // Earnings

                drawText(
                        content,
                        boldFont,
                        13,
                        LEFT_MARGIN,
                        y,
                        "EARNINGS"
                );

                drawRightAlignedText(
                        content,
                        boldFont,
                        11,
                        y,
                        "Amount (INR)"
                );

                y -= 25;

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Basic Salary",
                        payroll.getBasicSalary()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Allowances",
                        payroll.getAllowanceAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Incentive",
                        payroll.getIncentiveAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Overtime",
                        payroll.getOvertimeAmount()
                );

                drawLine(content, y + 12);

                y = drawAmountRow(
                        content,
                        boldFont,
                        y,
                        "Gross Salary",
                        payroll.getGrossSalary()
                );

                y -= 12;

                // Deductions

                drawText(
                        content,
                        boldFont,
                        13,
                        LEFT_MARGIN,
                        y,
                        "DEDUCTIONS"
                );

                drawRightAlignedText(
                        content,
                        boldFont,
                        11,
                        y,
                        "Amount (INR)"
                );

                y -= 25;

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Tax",
                        payroll.getTaxAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Provident Fund (PF)",
                        payroll.getPfAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Insurance",
                        payroll.getInsuranceAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Loan Deduction",
                        payroll.getLoanAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Unpaid Leave Deduction",
                        payroll.getUnpaidLeaveAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Absence Deduction",
                        payroll.getAbsenceAmount()
                );

                y = drawAmountRow(
                        content,
                        regularFont,
                        y,
                        "Half-day Deduction",
                        payroll.getHalfDayAmount()
                );

                drawLine(content, y + 12);

                y = drawAmountRow(
                        content,
                        boldFont,
                        y,
                        "Total Deductions",
                        payroll.getTotalDeduction()
                );

                y -= 12;

                drawLine(content, y + 12);

                // Net salary

                drawText(
                        content,
                        boldFont,
                        14,
                        LEFT_MARGIN,
                        y - 5,
                        "NET PAYABLE SALARY"
                );

                drawRightAlignedText(
                        content,
                        boldFont,
                        14,
                        y - 5,
                        formatAmount(
                                payroll.getNetSalary()
                        )
                );

                y -= 30;

                // Payment information

                if (payroll.getPaidAt() != null) {

                    String paidDate =
                            payroll.getPaidAt()
                                    .atZone(attendanceZone)
                                    .format(
                                            DateTimeFormatter.ofPattern(
                                                    "dd MMM yyyy",
                                                    Locale.ENGLISH
                                            )
                                    );

                    drawText(
                            content,
                            regularFont,
                            10,
                            LEFT_MARGIN,
                            y,
                            "Payment recorded on: "
                                    + paidDate
                    );

                } else {

                    drawText(
                            content,
                            regularFont,
                            10,
                            LEFT_MARGIN,
                            y,
                            "Payment confirmation pending."
                    );
                }

                y -= 30;

                drawText(
                        content,
                        regularFont,
                        9,
                        LEFT_MARGIN,
                        y,
                        "This is a system-generated payslip."
                );
            }

            document.save(outputStream);

            return outputStream.toByteArray();

        } catch (IOException | IllegalArgumentException exception) {

            throw new IllegalStateException(
                    "Unable to generate payslip PDF.",
                    exception
            );
        }
    }

    private float drawAmountRow(
            PDPageContentStream content,
            PDFont font,
            float y,
            String label,
            BigDecimal amount) throws IOException {

        drawText(
                content,
                font,
                11,
                LEFT_MARGIN,
                y,
                label
        );

        drawRightAlignedText(
                content,
                font,
                11,
                y,
                formatAmount(amount)
        );

        return y - ROW_HEIGHT;
    }

    private void drawText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            float x,
            float y,
            String text) throws IOException {

        content.beginText();

        content.setFont(
                font,
                fontSize
        );

        content.newLineAtOffset(
                x,
                y
        );

        content.showText(text);

        content.endText();
    }

    private void drawRightAlignedText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            float y,
            String text) throws IOException {

        float textWidth =
                font.getStringWidth(text)
                        / 1000
                        * fontSize;

        float x = RIGHT_MARGIN - textWidth;

        drawText(
                content,
                font,
                fontSize,
                x,
                y,
                text
        );
    }

    private float drawWrappedText(
            PDPageContentStream content,
            PDFont font,
            float fontSize,
            float x,
            float y,
            String text) throws IOException {

        String remaining = text
                .replaceAll("\\s+", " ")
                .trim();

        float maxWidth =
                RIGHT_MARGIN - x;

        while (!remaining.isEmpty()) {

            int end = remaining.length();

            while (end > 1

                    && font.getStringWidth(
                    remaining.substring(0, end)
            ) / 1000 * fontSize > maxWidth) {

                end--;
            }

            if (end < remaining.length()) {

                int space = remaining.lastIndexOf(
                        ' ',
                        end - 1
                );

                if (space > 0) {

                    end = space;
                }
            }

            String line = remaining
                    .substring(0, end)
                    .trim();

            drawText(
                    content,
                    font,
                    fontSize,
                    x,
                    y,
                    line
            );

            y -= fontSize + 8;

            remaining = remaining
                    .substring(end)
                    .trim();
        }

        return y;
    }

    private void drawLine(
            PDPageContentStream content,
            float y) throws IOException {

        content.setLineWidth(0.5f);

        content.moveTo(
                LEFT_MARGIN,
                y
        );

        content.lineTo(
                RIGHT_MARGIN,
                y
        );

        content.stroke();
    }

    private String formatAmount(
            BigDecimal amount) {

        return String.format(
                Locale.US,
                "%,.2f",
                amount
        );
    }

    private Employee requireCurrentEmployee() {

        Integer userId =
                authorizationService.getCurrentUserId();

        User user = userManagementService
                .getUserById(userId);

        Employee employee = user.getEmployee();

        if (employee == null) {

            throw new AccessDeniedException(
                    "No employee profile is associated "
                            + "with this user."
            );
        }

        if (employee.getStatus()
                != EmployeeStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Employee profile is not active."
            );
        }

        return employee;
    }
}