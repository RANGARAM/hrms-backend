package com.hrms.backend.payroll.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record EmployeeSalaryResponse(

        Integer salaryId,
        Integer employeeId,
        BigDecimal basicSalary,
        BigDecimal allowanceAmount,
        BigDecimal pfAmount,
        BigDecimal insuranceAmount,
        BigDecimal overtimeRate,
        BigDecimal fixedGrossSalary,
        Instant createdAt,
        Instant updatedAt

) {
}