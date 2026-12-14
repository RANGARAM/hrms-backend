package com.hrms.backend.leave.dto;

import java.time.Instant;

public record LeaveBalanceResponse(

        Integer balanceId,

        Integer employeeId,

        Integer leaveTypeId,

        String leaveName,

        Integer balanceYear,

        Integer allocatedDays,

        Integer usedDays,

        Integer remainingDays,

        Instant createdAt,

        Instant updatedAt

) {
}