package com.hrms.backend.leave.repository;

import com.hrms.backend.leave.entity.LeaveBalance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository
        extends JpaRepository<LeaveBalance, Integer> {

    Optional<LeaveBalance>
    findByEmployeeIdAndLeaveType_LeaveTypeIdAndBalanceYear(
            Integer employeeId,
            Integer leaveTypeId,
            Integer balanceYear
    );

    List<LeaveBalance>
    findByEmployeeIdAndBalanceYearOrderByLeaveType_LeaveNameAsc(
            Integer employeeId,
            Integer balanceYear
    );
}