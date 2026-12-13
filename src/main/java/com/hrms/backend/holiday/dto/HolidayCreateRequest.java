package com.hrms.backend.holiday.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record HolidayCreateRequest(

        @NotBlank
        @Size(max = 100)
        String holidayName,

        @NotNull
        LocalDate holidayDate,

        @Size(max = 255)
        String description

) {
}