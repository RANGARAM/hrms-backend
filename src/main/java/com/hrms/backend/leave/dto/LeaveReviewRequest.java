package com.hrms.backend.leave.dto;

import jakarta.validation.constraints.Size;

public record LeaveReviewRequest(

        @Size(max = 500)
        String reviewRemarks

) {
}