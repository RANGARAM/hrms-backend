package com.hrms.backend.payroll.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record EmployeeSalaryCreateRequest(

        @NotNull
        @Positive
        Integer employeeId,

        @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = 10, fraction = 2)
        BigDecimal basicSalary,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal allowanceAmount,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal pfAmount,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal insuranceAmount,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal overtimeRate

) {
}