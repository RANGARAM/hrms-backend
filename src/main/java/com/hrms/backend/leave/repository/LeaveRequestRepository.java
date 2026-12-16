package com.hrms.backend.leave.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.hrms.backend.leave.entity.LeaveRequest;
import com.hrms.backend.leave.enums.LeaveStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveRequestRepository
        extends JpaRepository<LeaveRequest, Integer> {

    List<LeaveRequest>
    findByEmployeeIdOrderByStartDateDesc(
            Integer employeeId
    );

    @Query("""
            SELECT l
            FROM LeaveRequest l
            JOIN Employee e
                ON e.employeeId = l.employeeId
            WHERE e.managerId = :managerId
            AND l.status = :status
            ORDER BY l.startDate ASC
            """)
    List<LeaveRequest> findTeamLeaveRequestsByStatus(
            @Param("managerId") Integer managerId,
            @Param("status") LeaveStatus status
    );

    boolean existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Integer employeeId,
            Collection<LeaveStatus> statuses,
            LocalDate endDate,
            LocalDate startDate
    );

    boolean existsByEmployeeIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Integer employeeId,
            LeaveStatus status,
            LocalDate endDate,
            LocalDate startDate
    );

    Page<LeaveRequest> findByEmployeeIdOrderByStartDateDesc(Integer employeeId, Pageable pageable);

    @Query(value = """
            SELECT l
            FROM LeaveRequest l
            JOIN Employee e
                ON e.employeeId = l.employeeId
            WHERE e.managerId = :managerId
            AND l.status = :status
            ORDER BY l.startDate ASC, l.leaveRequestId ASC
            """, countQuery = """
            SELECT COUNT(l)
            FROM LeaveRequest l
            JOIN Employee e
                ON e.employeeId = l.employeeId
            WHERE e.managerId = :managerId
            AND l.status = :status
            """)
    Page<LeaveRequest> findTeamLeaveRequestsByStatus(@Param("managerId") Integer managerId, @Param("status") LeaveStatus status, Pageable pageable);
}
