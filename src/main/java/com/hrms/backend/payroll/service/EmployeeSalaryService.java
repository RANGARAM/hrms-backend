package com.hrms.backend.payroll.service;

import com.hrms.backend.common.dto.PaginationRequestDto;
import org.springframework.data.domain.Page;

import com.hrms.backend.payroll.dto.EmployeeSalaryCreateRequest;
import com.hrms.backend.payroll.dto.EmployeeSalaryUpdateRequest;
import com.hrms.backend.payroll.dto.EmployeeSalaryResponse;

import java.util.List;

public interface EmployeeSalaryService {

    EmployeeSalaryResponse createSalary(
            EmployeeSalaryCreateRequest request
    );

    EmployeeSalaryResponse updateSalary(
            Integer salaryId,
            EmployeeSalaryUpdateRequest request
    );

    EmployeeSalaryResponse getSalaryById(Integer salaryId);

    EmployeeSalaryResponse getSalaryByEmployeeId(Integer employeeId);

    List<EmployeeSalaryResponse> getAllSalaries();

    EmployeeSalaryResponse getMySalary();

    Page<EmployeeSalaryResponse> getAllSalariesPaginated(PaginationRequestDto paginationRequest, String search);
}
