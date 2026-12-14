package com.hrms.backend.payroll.dto;

import com.hrms.backend.payroll.enums.PayrollStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PayrollResponse(

        Integer payrollId,

        Integer employeeId,

        LocalDate payrollMonth,

        BigDecimal basicSalary,

        BigDecimal allowanceAmount,

        BigDecimal incentiveAmount,

        BigDecimal overtimeAmount,

        BigDecimal taxAmount,

        BigDecimal pfAmount,

        BigDecimal insuranceAmount,

        BigDecimal loanAmount,

        BigDecimal unpaidLeaveAmount,

        BigDecimal absenceAmount,

        BigDecimal halfDayAmount,

        BigDecimal grossSalary,

        BigDecimal totalDeduction,

        BigDecimal netSalary,

        PayrollStatus status,

        Instant paidAt,

        Instant createdAt,

        Instant updatedAt

) {
}