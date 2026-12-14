package com.hrms.backend.leave.dto;

import jakarta.validation.constraints.*;

public record LeaveBalanceCreateRequest(

        @NotNull
        @Positive
        Integer employeeId,

        @NotNull
        @Positive
        Integer leaveTypeId,

        @NotNull
        @Min(1900)
        @Max(9999)
        Integer balanceYear,

        @NotNull
        @Min(0)
        @Max(366)
        Integer allocatedDays

) {
}