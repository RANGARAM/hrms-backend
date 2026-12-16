package com.hrms.backend.timesheet.controller;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.util.PaginationUtils;

import com.hrms.backend.timesheet.dto.TimesheetSubmitRequest;
import com.hrms.backend.timesheet.dto.TimesheetReviewRequest;
import com.hrms.backend.timesheet.dto.TimesheetResponse;
import com.hrms.backend.timesheet.service.TimesheetService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class TimesheetController {

    private final TimesheetService timesheetService;

    public TimesheetController(
            TimesheetService timesheetService) {

        this.timesheetService = timesheetService;
    }

    @PostMapping("/timesheets")
    public ResponseEntity<TimesheetResponse> submitTimesheet(
            @Valid @RequestBody TimesheetSubmitRequest request) {

        return ResponseEntity.ok(
                timesheetService.submitTimesheet(request)
        );
    }

    @GetMapping("/timesheets/me")
    public ResponseEntity<List<TimesheetResponse>> getMyTimesheets() {

        return ResponseEntity.ok(
                timesheetService.getMyTimesheets()
        );
    }

    @GetMapping("/manager/timesheets/pending")
    public ResponseEntity<List<TimesheetResponse>> getPendingTeamTimesheets() {

        return ResponseEntity.ok(
                timesheetService.getPendingTeamTimesheets()
        );
    }

    @PutMapping("/timesheets/{timesheetId}/approve")
    public ResponseEntity<TimesheetResponse> approveTimesheet(
            @PathVariable Integer timesheetId,
            @Valid @RequestBody(required = false)
            TimesheetReviewRequest request) {

        String reviewRemarks = request == null
                ? null
                : request.reviewRemarks();

        return ResponseEntity.ok(
                timesheetService.approveTimesheet(
                        timesheetId,
                        reviewRemarks
                )
        );
    }

    @PutMapping("/timesheets/{timesheetId}/reject")
    public ResponseEntity<TimesheetResponse> rejectTimesheet(
            @PathVariable Integer timesheetId,
            @Valid @RequestBody TimesheetReviewRequest request) {

        return ResponseEntity.ok(
                timesheetService.rejectTimesheet(
                        timesheetId,
                        request.reviewRemarks()
                )
        );
    }

    @GetMapping("/timesheets/me/paginated")
    public ResponseEntity<PaginationResponseDto<TimesheetResponse>> getMyTimesheetsPaginated(@ModelAttribute PaginationRequestDto paginationRequest) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                timesheetService.getMyTimesheetsPaginated(paginationRequest)
        ));
    }

    @GetMapping("/manager/timesheets/pending/paginated")
    public ResponseEntity<PaginationResponseDto<TimesheetResponse>> getPendingTeamTimesheetsPaginated(@ModelAttribute PaginationRequestDto paginationRequest) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                timesheetService.getPendingTeamTimesheetsPaginated(paginationRequest)
        ));
    }
}
