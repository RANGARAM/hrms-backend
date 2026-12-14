package com.hrms.backend.leave.service;

import com.hrms.backend.leave.dto.LeaveTypeCreateRequest;
import com.hrms.backend.leave.dto.LeaveTypeUpdateRequest;
import com.hrms.backend.leave.dto.LeaveTypeResponse;

import java.util.List;

public interface LeaveTypeService {

    LeaveTypeResponse createLeaveType(
            LeaveTypeCreateRequest request
    );

    LeaveTypeResponse updateLeaveType(
            Integer leaveTypeId,
            LeaveTypeUpdateRequest request
    );

    LeaveTypeResponse getLeaveTypeById(
            Integer leaveTypeId
    );

    List<LeaveTypeResponse> getAllLeaveTypes();

    List<LeaveTypeResponse> getActiveLeaveTypes();
}