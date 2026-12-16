package com.hrms.backend.payroll.controller;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.util.PaginationUtils;

import com.hrms.backend.payroll.dto.EmployeeSalaryCreateRequest;
import com.hrms.backend.payroll.dto.EmployeeSalaryUpdateRequest;
import com.hrms.backend.payroll.dto.EmployeeSalaryResponse;

import com.hrms.backend.payroll.service.EmployeeSalaryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class EmployeeSalaryController {

    private final EmployeeSalaryService employeeSalaryService;

    public EmployeeSalaryController(
            EmployeeSalaryService employeeSalaryService) {

        this.employeeSalaryService = employeeSalaryService;
    }

    @PostMapping("/employee-salaries")
    public ResponseEntity<EmployeeSalaryResponse> createSalary(
            @Valid @RequestBody EmployeeSalaryCreateRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        employeeSalaryService.createSalary(request)
                );
    }

    @PutMapping("/employee-salaries/{salaryId}")
    public ResponseEntity<EmployeeSalaryResponse> updateSalary(
            @PathVariable Integer salaryId,
            @Valid @RequestBody EmployeeSalaryUpdateRequest request) {

        return ResponseEntity.ok(
                employeeSalaryService.updateSalary(
                        salaryId,
                        request
                )
        );
    }

    @GetMapping("/employee-salaries/{salaryId}")
    public ResponseEntity<EmployeeSalaryResponse> getSalaryById(
            @PathVariable Integer salaryId) {

        return ResponseEntity.ok(
                employeeSalaryService.getSalaryById(salaryId)
        );
    }

    @GetMapping("/employees/{employeeId}/salary")
    public ResponseEntity<EmployeeSalaryResponse> getSalaryByEmployeeId(
            @PathVariable Integer employeeId) {

        return ResponseEntity.ok(
                employeeSalaryService.getSalaryByEmployeeId(
                        employeeId
                )
        );
    }

    @GetMapping("/employee-salaries")
    public ResponseEntity<List<EmployeeSalaryResponse>> getAllSalaries() {

        return ResponseEntity.ok(
                employeeSalaryService.getAllSalaries()
        );
    }

    @GetMapping("/employee-salaries/me")
    public ResponseEntity<EmployeeSalaryResponse> getMySalary() {

        return ResponseEntity.ok(
                employeeSalaryService.getMySalary()
        );
    }

    @GetMapping("/employee-salaries/paginated")
    public ResponseEntity<PaginationResponseDto<EmployeeSalaryResponse>> getAllSalariesPaginated(@ModelAttribute PaginationRequestDto paginationRequest,
            @RequestParam(defaultValue = "") String search) {

        return ResponseEntity.ok(PaginationUtils.toResponse(
                employeeSalaryService.getAllSalariesPaginated(paginationRequest, search)
        ));
    }
}
