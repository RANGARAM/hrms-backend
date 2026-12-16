package com.hrms.backend.payroll.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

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

    Page<PayrollRecord> findByEmployeeIdOrderByPayrollMonthDesc(Integer employeeId, Pageable pageable);

    Page<PayrollRecord> findByEmployeeIdAndStatusInOrderByPayrollMonthDesc(Integer employeeId, Collection<PayrollStatus> statuses, Pageable pageable);

    @Query("""
            SELECT p FROM PayrollRecord p
            WHERE p.payrollMonth = :payrollMonth AND (:status IS NULL OR p.status = :status) AND (
                :search = '%%'
                OR LOWER(CONCAT('Employee #', CAST(p.employeeId AS String))) LIKE :search ESCAPE '!'
                OR (:canViewEmployees = true AND EXISTS (
                    SELECT e.employeeId FROM Employee e
                    WHERE e.employeeId = p.employeeId
                    AND LOWER(CONCAT(e.firstName, ' ', e.lastName, ' (', e.employeeCode, ')'))
                        LIKE :search ESCAPE '!'
                ))
            )
            """)
    Page<PayrollRecord> searchPaginated(@Param("payrollMonth") LocalDate payrollMonth, @Param("status") PayrollStatus status,
            @Param("search") String search,
            @Param("canViewEmployees") boolean canViewEmployees, Pageable pageable);
}
