package com.hrms.backend.payroll.service;

public interface PayslipService {

    byte[] generateMyPayslip(Integer payrollId);
}