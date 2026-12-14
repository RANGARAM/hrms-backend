package com.hrms.backend.leave.repository;

import com.hrms.backend.leave.entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LeaveTypeRepository
        extends JpaRepository<LeaveType, Integer> {

    boolean existsByLeaveNameIgnoreCase(String leaveName);

    boolean existsByLeaveNameIgnoreCaseAndLeaveTypeIdNot(
            String leaveName,
            Integer leaveTypeId
    );

    List<LeaveType> findAllByOrderByLeaveNameAsc();

    List<LeaveType> findByActiveTrueOrderByLeaveNameAsc();

    @Query(value = """
        SELECT
            (SELECT COUNT(*)
             FROM leave_balance
             WHERE leave_type_id = :leaveTypeId)
            +
            (SELECT COUNT(*)
             FROM leave_requests
             WHERE leave_type_id = :leaveTypeId)
        """, nativeQuery = true)
    long countLeaveTypeUsage(
            @Param("leaveTypeId") Integer leaveTypeId
    );
}