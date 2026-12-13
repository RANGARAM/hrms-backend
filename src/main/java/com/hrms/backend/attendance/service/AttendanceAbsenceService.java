package com.hrms.backend.attendance.service;

import java.time.Instant;
import java.util.List;

public interface AttendanceAbsenceService {

    List<Integer> getExpiredEmployeeIds(Instant now);

    int markExpiredPendingAttendance(
            Integer employeeId,
            Instant now
    );

    List<Integer> getActiveEmployeeIds();

    int markAbsentForNoCheckIn(
            Integer employeeId,
            Instant now
    );
}
