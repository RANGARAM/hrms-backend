package com.hrms.backend.payroll.repository;

import com.hrms.backend.payroll.entity.EmployeeSalary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeSalaryRepository
        extends JpaRepository<EmployeeSalary, Integer> {

    boolean existsByEmployeeId(Integer employeeId);

    Optional<EmployeeSalary> findByEmployeeId(Integer employeeId);
}