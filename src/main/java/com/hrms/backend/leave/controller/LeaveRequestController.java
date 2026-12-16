package com.hrms.backend.leave.controller;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.util.PaginationUtils;

import com.hrms.backend.leave.dto.LeaveApplyRequest;
import com.hrms.backend.leave.dto.LeaveReviewRequest;
import com.hrms.backend.leave.dto.LeaveRequestResponse;

import com.hrms.backend.leave.service.LeaveRequestService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class LeaveRequestController {

    private final LeaveRequestService leaveRequestService;

    public LeaveRequestController(
            LeaveRequestService leaveRequestService) {

        this.leaveRequestService = leaveRequestService;
    }

    @PostMapping("/leave-requests")
    public ResponseEntity<LeaveRequestResponse> applyLeave(
            @Valid @RequestBody LeaveApplyRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        leaveRequestService.applyLeave(request)
                );
    }

    @GetMapping("/leave-requests/me")
    public ResponseEntity<List<LeaveRequestResponse>> getMyLeaveRequests() {

        return ResponseEntity.ok(
                leaveRequestService.getMyLeaveRequests()
        );
    }

    @GetMapping("/manager/leave-requests/pending")
    public ResponseEntity<List<LeaveRequestResponse>> getPendingTeamLeaveRequests() {

        return ResponseEntity.ok(
                leaveRequestService.getPendingTeamLeaveRequests()
        );
    }

    @PutMapping("/leave-requests/{leaveRequestId}/approve")
    public ResponseEntity<LeaveRequestResponse> approveLeave(
            @PathVariable Integer leaveRequestId,
            @Valid @RequestBody(required = false)
            LeaveReviewRequest request) {

        String reviewRemarks = request == null
                ? null
                : request.reviewRemarks();

        return ResponseEntity.ok(
                leaveRequestService.approveLeave(
                        leaveRequestId,
                        reviewRemarks
                )
        );
    }

    @PutMapping("/leave-requests/{leaveRequestId}/reject")
    public ResponseEntity<LeaveRequestResponse> rejectLeave(
            @PathVariable Integer leaveRequestId,
            @Valid @RequestBody LeaveReviewRequest request) {

        return ResponseEntity.ok(
                leaveRequestService.rejectLeave(
                        leaveRequestId,
                        request.reviewRemarks()
                )
        );
    }

    @PutMapping("/leave-requests/{leaveRequestId}/cancel")
    public ResponseEntity<LeaveRequestResponse> cancelLeave(
            @PathVariable Integer leaveRequestId) {

        return ResponseEntity.ok(
                leaveRequestService.cancelLeave(
                        leaveRequestId
                )
        );
    }

    @GetMapping("/leave-requests/me/paginated")
    public ResponseEntity<PaginationResponseDto<LeaveRequestResponse>> getMyLeaveRequestsPaginated(@ModelAttribute PaginationRequestDto paginationRequest) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                leaveRequestService.getMyLeaveRequestsPaginated(paginationRequest)
        ));
    }

    @GetMapping("/manager/leave-requests/pending/paginated")
    public ResponseEntity<PaginationResponseDto<LeaveRequestResponse>> getPendingTeamLeaveRequestsPaginated(@ModelAttribute PaginationRequestDto paginationRequest) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                leaveRequestService.getPendingTeamLeaveRequestsPaginated(paginationRequest)
        ));
    }
}
