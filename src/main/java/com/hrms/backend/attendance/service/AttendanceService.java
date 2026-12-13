package com.hrms.backend.attendance.service;

import java.time.LocalDate;
import java.util.List;

import com.hrms.backend.attendance.dto.AttendanceResponse;

public interface AttendanceService {

    AttendanceResponse checkIn();

    AttendanceResponse checkOut();

    List<AttendanceResponse> getMyAttendance(
            LocalDate from,
            LocalDate to
    );

    List<AttendanceResponse> getEmployeeAttendance(
            Integer employeeId,
            LocalDate from,
            LocalDate to
    );
}