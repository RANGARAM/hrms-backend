package com.hrms.backend.leave.dto;

import jakarta.validation.constraints.*;

public record LeaveTypeUpdateRequest(

        @NotBlank
        @Size(max = 100)
        String leaveName,

        @NotNull
        @Min(0)
        @Max(366)
        Integer daysPerYear,

        @NotNull
        Boolean paid,

        @NotNull
        Boolean active

) {
}