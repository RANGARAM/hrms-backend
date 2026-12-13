package com.hrms.backend.attendance.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.hrms.backend.attendance.enums.AttendanceStatus;

public record AttendanceResponse(

        Integer attendanceId,

        Integer employeeId,

        Integer shiftId,

        String shiftName,

        LocalDate attendanceDate,

        Instant shiftStartAt,

        Instant shiftEndAt,

        Integer graceMinutes,

        Instant checkIn,

        Instant checkOut,

        Instant checkOutDeadline,

        AttendanceStatus status,

        Integer lateMinutes,

        Integer earlyDepartureMinutes,

        Integer workedMinutes,

        Integer overtimeMinutes,

        Instant createdAt,

        Instant updatedAt

) {
}