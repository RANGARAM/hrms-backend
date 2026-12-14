package com.hrms.backend.leave.service;

import com.hrms.backend.leave.dto.LeaveBalanceCreateRequest;
import com.hrms.backend.leave.dto.LeaveBalanceUpdateRequest;
import com.hrms.backend.leave.dto.LeaveBalanceResponse;

import java.util.List;

public interface LeaveBalanceService {

    LeaveBalanceResponse createLeaveBalance(
            LeaveBalanceCreateRequest request
    );

    LeaveBalanceResponse updateLeaveBalance(
            Integer balanceId,
            LeaveBalanceUpdateRequest request
    );

    List<LeaveBalanceResponse> getEmployeeLeaveBalances(
            Integer employeeId,
            Integer balanceYear
    );

    List<LeaveBalanceResponse> getMyLeaveBalances(
            Integer balanceYear
    );
}