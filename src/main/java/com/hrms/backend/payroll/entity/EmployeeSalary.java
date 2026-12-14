package com.hrms.backend.payroll.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "employee_salaries",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_employee_salary",
                        columnNames = "employee_id"
                )
        }
)
public class EmployeeSalary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "salary_id")
    private Integer salaryId;

    @Column(name = "employee_id", nullable = false)
    private Integer employeeId;

    @Column(
            name = "basic_salary",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal basicSalary;

    @Column(
            name = "allowance_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal allowanceAmount = BigDecimal.ZERO;

    @Column(
            name = "pf_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal pfAmount = BigDecimal.ZERO;

    @Column(
            name = "insurance_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal insuranceAmount = BigDecimal.ZERO;

    @Column(
            name = "overtime_rate",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal overtimeRate = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Integer getSalaryId() {
        return salaryId;
    }

    public void setSalaryId(Integer salaryId) {
        this.salaryId = salaryId;
    }

    public Integer getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Integer employeeId) {
        this.employeeId = employeeId;
    }

    public BigDecimal getBasicSalary() {
        return basicSalary;
    }

    public void setBasicSalary(BigDecimal basicSalary) {
        this.basicSalary = basicSalary;
    }

    public BigDecimal getAllowanceAmount() {
        return allowanceAmount;
    }

    public void setAllowanceAmount(BigDecimal allowanceAmount) {
        this.allowanceAmount = allowanceAmount;
    }

    public BigDecimal getPfAmount() {
        return pfAmount;
    }

    public void setPfAmount(BigDecimal pfAmount) {
        this.pfAmount = pfAmount;
    }

    public BigDecimal getInsuranceAmount() {
        return insuranceAmount;
    }

    public void setInsuranceAmount(BigDecimal insuranceAmount) {
        this.insuranceAmount = insuranceAmount;
    }

    public BigDecimal getOvertimeRate() {
        return overtimeRate;
    }

    public void setOvertimeRate(BigDecimal overtimeRate) {
        this.overtimeRate = overtimeRate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}