package com.hrms.backend.leave.dto;

import jakarta.validation.constraints.*;

public record LeaveBalanceUpdateRequest(

        @NotNull
        @Min(0)
        @Max(366)
        Integer allocatedDays

) {
}