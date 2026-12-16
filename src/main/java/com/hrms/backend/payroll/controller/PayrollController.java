package com.hrms.backend.payroll.controller;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.util.PaginationUtils;

import com.hrms.backend.payroll.dto.PayrollGenerateRequest;
import com.hrms.backend.payroll.dto.PayrollResponse;
import com.hrms.backend.payroll.enums.PayrollStatus;
import com.hrms.backend.payroll.service.PayrollService;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class PayrollController {

    private final PayrollService payrollService;

    public PayrollController(
            PayrollService payrollService) {

        this.payrollService = payrollService;
    }

    @PostMapping("/payroll/generate")
    public ResponseEntity<PayrollResponse> generatePayroll(
            @Valid @RequestBody PayrollGenerateRequest request) {

        return ResponseEntity.ok(
                payrollService.generatePayroll(request)
        );
    }

    @PutMapping("/payroll/{payrollId}/process")
    public ResponseEntity<PayrollResponse> processPayroll(
            @PathVariable Integer payrollId) {

        return ResponseEntity.ok(
                payrollService.processPayroll(payrollId)
        );
    }

    @PutMapping("/payroll/{payrollId}/pay")
    public ResponseEntity<PayrollResponse> markPayrollAsPaid(
            @PathVariable Integer payrollId) {

        return ResponseEntity.ok(
                payrollService.markPayrollAsPaid(payrollId)
        );
    }

    @GetMapping("/payroll/{payrollId}")
    public ResponseEntity<PayrollResponse> getPayrollById(
            @PathVariable Integer payrollId) {

        return ResponseEntity.ok(
                payrollService.getPayrollById(payrollId)
        );
    }

    @GetMapping("/payroll")
    public ResponseEntity<List<PayrollResponse>> getMonthlyPayroll(

            @RequestParam
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE
            )
            LocalDate payrollMonth,

            @RequestParam(required = false)
            PayrollStatus status) {

        return ResponseEntity.ok(
                payrollService.getMonthlyPayroll(
                        payrollMonth,
                        status
                )
        );
    }

    @GetMapping("/employees/{employeeId}/payroll")
    public ResponseEntity<List<PayrollResponse>> getEmployeePayrollHistory(
            @PathVariable Integer employeeId) {

        return ResponseEntity.ok(
                payrollService.getEmployeePayrollHistory(
                        employeeId
                )
        );
    }

    @GetMapping("/payroll/me")
    public ResponseEntity<List<PayrollResponse>> getMyPayrollHistory() {

        return ResponseEntity.ok(
                payrollService.getMyPayrollHistory()
        );
    }

    @GetMapping("/payroll/paginated")
    public ResponseEntity<PaginationResponseDto<PayrollResponse>> getMonthlyPayrollPaginated(

            @RequestParam
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE
            )
            LocalDate payrollMonth,

            @RequestParam(required = false)
            PayrollStatus status, @ModelAttribute PaginationRequestDto paginationRequest,
            @RequestParam(defaultValue = "") String search) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                payrollService.getMonthlyPayrollPaginated(
                        payrollMonth,
                        status, paginationRequest, search
                )
        ));
    }

    @GetMapping("/employees/{employeeId}/payroll/paginated")
    public ResponseEntity<PaginationResponseDto<PayrollResponse>> getEmployeePayrollHistoryPaginated(
            @PathVariable Integer employeeId, @ModelAttribute PaginationRequestDto paginationRequest) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                payrollService.getEmployeePayrollHistoryPaginated(
                        employeeId, paginationRequest
                )
        ));
    }

    @GetMapping("/payroll/me/paginated")
    public ResponseEntity<PaginationResponseDto<PayrollResponse>> getMyPayrollHistoryPaginated(@ModelAttribute PaginationRequestDto paginationRequest) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                payrollService.getMyPayrollHistoryPaginated(paginationRequest)
        ));
    }
}
