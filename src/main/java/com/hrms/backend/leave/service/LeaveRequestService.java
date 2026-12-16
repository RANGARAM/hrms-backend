package com.hrms.backend.leave.service;

import com.hrms.backend.common.dto.PaginationRequestDto;
import org.springframework.data.domain.Page;

import com.hrms.backend.leave.dto.LeaveApplyRequest;
import com.hrms.backend.leave.dto.LeaveRequestResponse;

import java.util.List;

public interface LeaveRequestService {

    LeaveRequestResponse applyLeave(
            LeaveApplyRequest request
    );

    List<LeaveRequestResponse> getMyLeaveRequests();

    List<LeaveRequestResponse> getPendingTeamLeaveRequests();

    LeaveRequestResponse approveLeave(
            Integer leaveRequestId,
            String reviewRemarks
    );

    LeaveRequestResponse rejectLeave(
            Integer leaveRequestId,
            String reviewRemarks
    );

    LeaveRequestResponse cancelLeave(
            Integer leaveRequestId
    );

    Page<LeaveRequestResponse> getMyLeaveRequestsPaginated(PaginationRequestDto paginationRequest);

    Page<LeaveRequestResponse> getPendingTeamLeaveRequestsPaginated(PaginationRequestDto paginationRequest);
}
