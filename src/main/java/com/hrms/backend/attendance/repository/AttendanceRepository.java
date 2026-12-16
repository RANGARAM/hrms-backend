package com.hrms.backend.attendance.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.hrms.backend.attendance.entity.AttendanceRecord;
import com.hrms.backend.attendance.enums.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<AttendanceRecord, Integer> {

    Optional<AttendanceRecord> findByEmployeeIdAndAttendanceDate(Integer employeeId, LocalDate attendanceDate);

    List<AttendanceRecord> findByEmployeeIdAndStatus(
            Integer employeeId,
            AttendanceStatus status
    );

    List<AttendanceRecord> findByEmployeeIdOrderByAttendanceDateDesc(Integer employeeId);

    List<AttendanceRecord> findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(Integer employee, LocalDate from, LocalDate to);

    boolean existsByShift_ShiftId(Integer shiftId);


    @Query("""
          SELECT DISTINCT e.employeeId
          FROM AttendanceRecord e
          WHERE e.status = :status
          AND e.checkOut IS NULL
          AND e.shiftEndAt <= :cutoff 
          """)
    List<Integer> findEmployeeIdsWithExpiredPendingAttendance(
            @Param("status") AttendanceStatus status,
            @Param("cutoff")Instant cutoff
            );

    Page<AttendanceRecord> findByEmployeeIdOrderByAttendanceDateDesc(Integer employeeId, Pageable pageable);

    Page<AttendanceRecord> findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(Integer employeeId, LocalDate from, LocalDate to, Pageable pageable);
}
