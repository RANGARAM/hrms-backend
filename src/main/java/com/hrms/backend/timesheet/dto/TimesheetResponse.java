package com.hrms.backend.timesheet.dto;

import com.hrms.backend.timesheet.enums.TimesheetStatus;

import java.time.Instant;
import java.time.LocalDate;

public record TimesheetResponse(

        Integer timesheetId,

        Integer attendanceId,

        Integer employeeId,

        LocalDate workDate,

        String workDescription,

        Integer attendanceWorkedMinutes,

        Integer attendanceOvertimeMinutes,

        Integer workedMinutes,

        Integer overtimeMinutes,

        TimesheetStatus status,

        Integer reviewedBy,

        Instant reviewedAt,

        String reviewRemarks,

        Instant createdAt,

        Instant updatedAt

) {
}