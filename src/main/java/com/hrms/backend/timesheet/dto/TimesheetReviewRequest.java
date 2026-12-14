package com.hrms.backend.timesheet.dto;

import jakarta.validation.constraints.Size;

public record TimesheetReviewRequest(

        @Size(max = 500)
        String reviewRemarks

) {
}