package com.hrms.backend.leave.controller;

import com.hrms.backend.leave.dto.LeaveBalanceCreateRequest;
import com.hrms.backend.leave.dto.LeaveBalanceUpdateRequest;
import com.hrms.backend.leave.dto.LeaveBalanceResponse;
import com.hrms.backend.leave.service.LeaveBalanceService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class LeaveBalanceController {

    private final LeaveBalanceService leaveBalanceService;

    public LeaveBalanceController(
            LeaveBalanceService leaveBalanceService) {

        this.leaveBalanceService = leaveBalanceService;
    }

    @PostMapping("/leave-balances")
    public ResponseEntity<LeaveBalanceResponse> createLeaveBalance(
            @Valid @RequestBody LeaveBalanceCreateRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        leaveBalanceService.createLeaveBalance(request)
                );
    }

    @PutMapping("/leave-balances/{balanceId}")
    public ResponseEntity<LeaveBalanceResponse> updateLeaveBalance(
            @PathVariable Integer balanceId,
            @Valid @RequestBody LeaveBalanceUpdateRequest request) {

        return ResponseEntity.ok(
                leaveBalanceService.updateLeaveBalance(
                        balanceId,
                        request
                )
        );
    }

    @GetMapping("/employees/{employeeId}/leave-balances")
    public ResponseEntity<List<LeaveBalanceResponse>> getEmployeeLeaveBalances(
            @PathVariable Integer employeeId,
            @RequestParam Integer balanceYear) {

        return ResponseEntity.ok(
                leaveBalanceService.getEmployeeLeaveBalances(
                        employeeId,
                        balanceYear
                )
        );
    }

    @GetMapping("/leave-balances/me")
    public ResponseEntity<List<LeaveBalanceResponse>> getMyLeaveBalances(
            @RequestParam Integer balanceYear) {

        return ResponseEntity.ok(
                leaveBalanceService.getMyLeaveBalances(
                        balanceYear
                )
        );
    }
}