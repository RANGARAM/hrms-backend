package com.hrms.backend.payroll.repository;

import com.hrms.backend.payroll.entity.PayrollRecord;
import com.hrms.backend.payroll.enums.PayrollStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PayrollRecordRepository
        extends JpaRepository<PayrollRecord, Integer> {

    boolean existsByEmployeeIdAndPayrollMonth(
            Integer employeeId,
            LocalDate payrollMonth
    );

    Optional<PayrollRecord> findByEmployeeIdAndPayrollMonth(
            Integer employeeId,
            LocalDate payrollMonth
    );

    List<PayrollRecord> findByPayrollMonthOrderByEmployeeIdAsc(
            LocalDate payrollMonth
    );

    List<PayrollRecord> findByPayrollMonthAndStatusOrderByEmployeeIdAsc(
            LocalDate payrollMonth,
            PayrollStatus status
    );

    List<PayrollRecord> findByEmployeeIdOrderByPayrollMonthDesc(
            Integer employeeId
    );

    List<PayrollRecord> findByEmployeeIdAndStatusInOrderByPayrollMonthDesc(
            Integer employeeId,
            Collection<PayrollStatus> statuses
    );
}