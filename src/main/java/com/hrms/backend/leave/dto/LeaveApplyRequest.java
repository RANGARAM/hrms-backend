package com.hrms.backend.leave.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record LeaveApplyRequest(

        @NotNull
        @Positive
        Integer leaveTypeId,

        @NotNull
        LocalDate startDate,

        @NotNull
        LocalDate endDate,

        @NotBlank
        @Size(max = 500)
        String reason

) {
}