package com.hrms.backend.holiday.dto;

import java.time.Instant;
import java.time.LocalDate;

public record HolidayResponse(

        Integer holidayId,

        String holidayName,

        LocalDate holidayDate,

        String description,

        Instant createdAt,

        Instant updatedAt

) {
}