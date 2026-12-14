package com.hrms.backend.timesheet.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TimesheetSubmitRequest(

        @NotNull
        @PastOrPresent
        LocalDate workDate,

        @NotBlank
        @Size(max = 500)
        String workDescription,

        @NotNull
        @Min(1)
        Integer workedMinutes,

        @NotNull
        @Min(0)
        Integer overtimeMinutes

) {
}