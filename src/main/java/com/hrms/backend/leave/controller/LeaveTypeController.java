package com.hrms.backend.leave.controller;

import com.hrms.backend.leave.dto.LeaveTypeCreateRequest;
import com.hrms.backend.leave.dto.LeaveTypeUpdateRequest;
import com.hrms.backend.leave.dto.LeaveTypeResponse;
import com.hrms.backend.leave.service.LeaveTypeService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/leave-types")
public class LeaveTypeController {

    private final LeaveTypeService leaveTypeService;

    public LeaveTypeController(
            LeaveTypeService leaveTypeService) {

        this.leaveTypeService = leaveTypeService;
    }

    @PostMapping
    public ResponseEntity<LeaveTypeResponse> createLeaveType(
            @Valid @RequestBody LeaveTypeCreateRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        leaveTypeService.createLeaveType(request)
                );
    }

    @PutMapping("/{leaveTypeId}")
    public ResponseEntity<LeaveTypeResponse> updateLeaveType(
            @PathVariable Integer leaveTypeId,
            @Valid @RequestBody LeaveTypeUpdateRequest request) {

        return ResponseEntity.ok(
                leaveTypeService.updateLeaveType(
                        leaveTypeId,
                        request
                )
        );
    }

    @GetMapping("/{leaveTypeId}")
    public ResponseEntity<LeaveTypeResponse> getLeaveTypeById(
            @PathVariable Integer leaveTypeId) {

        return ResponseEntity.ok(
                leaveTypeService.getLeaveTypeById(leaveTypeId)
        );
    }

    @GetMapping
    public ResponseEntity<List<LeaveTypeResponse>> getAllLeaveTypes() {

        return ResponseEntity.ok(
                leaveTypeService.getAllLeaveTypes()
        );
    }

    @GetMapping("/active")
    public ResponseEntity<List<LeaveTypeResponse>> getActiveLeaveTypes() {

        return ResponseEntity.ok(
                leaveTypeService.getActiveLeaveTypes()
        );
    }
}