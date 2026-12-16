package com.hrms.backend.payroll.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hrms.backend.payroll.entity.EmployeeSalary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeSalaryRepository
        extends JpaRepository<EmployeeSalary, Integer> {

    boolean existsByEmployeeId(Integer employeeId);

    Optional<EmployeeSalary> findByEmployeeId(Integer employeeId);

    @Query("""
            SELECT s FROM EmployeeSalary s
            WHERE (
                :search = '%%'
                OR LOWER(CONCAT('Employee #', CAST(s.employeeId AS String))) LIKE :search ESCAPE '!'
                OR (:canViewEmployees = true AND EXISTS (
                    SELECT e.employeeId FROM Employee e
                    WHERE e.employeeId = s.employeeId
                    AND LOWER(CONCAT(e.firstName, ' ', e.lastName, ' (', e.employeeCode, ')'))
                        LIKE :search ESCAPE '!'
                ))
            )
            """)
    Page<EmployeeSalary> searchPaginated(@Param("search") String search,
            @Param("canViewEmployees") boolean canViewEmployees, Pageable pageable);
}
