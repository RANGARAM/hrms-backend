package com.hrms.backend.leave.dto;

import java.time.Instant;

public record LeaveTypeResponse(

        Integer leaveTypeId,

        String leaveName,

        Integer daysPerYear,

        Boolean paid,

        Boolean active,

        Instant createdAt,

        Instant updatedAt

) {
}