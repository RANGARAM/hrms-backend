package com.hrms.backend.payroll.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PayrollGenerateRequest(

        @NotNull
        @Positive
        Integer employeeId,

        @NotNull
        LocalDate payrollMonth,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal incentiveAmount,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal taxAmount,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal loanAmount

) {
}