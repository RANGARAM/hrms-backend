package com.hrms.backend.leave.dto;

import com.hrms.backend.leave.enums.LeaveStatus;

import java.time.Instant;
import java.time.LocalDate;

public record LeaveRequestResponse(

        Integer leaveRequestId,

        Integer employeeId,

        Integer leaveTypeId,

        String leaveName,

        Boolean paid,

        LocalDate startDate,

        LocalDate endDate,

        Integer totalDays,

        String reason,

        LeaveStatus status,

        Integer reviewedBy,

        Instant reviewedAt,

        String reviewRemarks,

        Instant createdAt,

        Instant updatedAt

) {
}