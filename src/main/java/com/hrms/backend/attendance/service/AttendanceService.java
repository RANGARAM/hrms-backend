package com.hrms.backend.attendance.service;

import com.hrms.backend.common.dto.PaginationRequestDto;
import org.springframework.data.domain.Page;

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

    Page<AttendanceResponse> getMyAttendancePaginated(LocalDate from,
            LocalDate to, PaginationRequestDto paginationRequest);

    Page<AttendanceResponse> getEmployeeAttendancePaginated(Integer employeeId,
            LocalDate from,
            LocalDate to, PaginationRequestDto paginationRequest);
}
