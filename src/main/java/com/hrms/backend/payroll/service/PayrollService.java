package com.hrms.backend.payroll.service;

import com.hrms.backend.payroll.dto.PayrollGenerateRequest;
import com.hrms.backend.payroll.dto.PayrollResponse;
import com.hrms.backend.payroll.enums.PayrollStatus;

import java.time.LocalDate;
import java.util.List;

public interface PayrollService {

    PayrollResponse generatePayroll(
            PayrollGenerateRequest request
    );

    PayrollResponse processPayroll(
            Integer payrollId
    );

    PayrollResponse markPayrollAsPaid(
            Integer payrollId
    );

    PayrollResponse getPayrollById(
            Integer payrollId
    );

    List<PayrollResponse> getMonthlyPayroll(
            LocalDate payrollMonth,
            PayrollStatus status
    );

    List<PayrollResponse> getEmployeePayrollHistory(
            Integer employeeId
    );

    List<PayrollResponse> getMyPayrollHistory();
}