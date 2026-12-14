package com.hrms.backend.timesheet.repository;

import com.hrms.backend.timesheet.entity.Timesheet;
import com.hrms.backend.timesheet.enums.TimesheetStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TimesheetRepository
        extends JpaRepository<Timesheet, Integer> {

    Optional<Timesheet> findByAttendance_AttendanceId(
            Integer attendanceId
    );

    List<Timesheet>
    findByAttendance_EmployeeIdOrderByAttendance_AttendanceDateDesc(
            Integer employeeId
    );

    @Query("""
            SELECT t
            FROM Timesheet t
            JOIN Employee e
                ON e.employeeId = t.attendance.employeeId
            WHERE e.managerId = :managerId
            AND t.status = :status
            ORDER BY t.attendance.attendanceDate DESC
            """)
    List<Timesheet> findTeamTimesheetsByStatus(
            @Param("managerId") Integer managerId,
            @Param("status") TimesheetStatus status
    );
}