package com.hrms.backend.payroll.entity;

import com.hrms.backend.payroll.enums.PayrollStatus;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "payroll_records",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_employee_payroll_month",
                        columnNames = {
                                "employee_id",
                                "payroll_month"
                        }
                )
        }
)
public class PayrollRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payroll_id")
    private Integer payrollId;

    @Column(name = "employee_id", nullable = false)
    private Integer employeeId;

    @Column(name = "payroll_month", nullable = false)
    private LocalDate payrollMonth;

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
            name = "incentive_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal incentiveAmount = BigDecimal.ZERO;

    @Column(
            name = "overtime_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal overtimeAmount = BigDecimal.ZERO;

    @Column(
            name = "tax_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal taxAmount = BigDecimal.ZERO;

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
            name = "loan_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal loanAmount = BigDecimal.ZERO;

    @Column(
            name = "unpaid_leave_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal unpaidLeaveAmount = BigDecimal.ZERO;

    @Column(
            name = "absence_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal absenceAmount = BigDecimal.ZERO;

    @Column(
            name = "half_day_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal halfDayAmount = BigDecimal.ZERO;

    @Column(
            name = "gross_salary",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal grossSalary;

    @Column(
            name = "total_deduction",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal totalDeduction;

    @Column(
            name = "net_salary",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal netSalary;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PayrollStatus status = PayrollStatus.DRAFT;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Integer getPayrollId() {
        return payrollId;
    }

    public void setPayrollId(Integer payrollId) {
        this.payrollId = payrollId;
    }

    public Integer getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Integer employeeId) {
        this.employeeId = employeeId;
    }

    public LocalDate getPayrollMonth() {
        return payrollMonth;
    }

    public void setPayrollMonth(LocalDate payrollMonth) {
        this.payrollMonth = payrollMonth;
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

    public BigDecimal getIncentiveAmount() {
        return incentiveAmount;
    }

    public void setIncentiveAmount(BigDecimal incentiveAmount) {
        this.incentiveAmount = incentiveAmount;
    }

    public BigDecimal getOvertimeAmount() {
        return overtimeAmount;
    }

    public void setOvertimeAmount(BigDecimal overtimeAmount) {
        this.overtimeAmount = overtimeAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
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

    public BigDecimal getLoanAmount() {
        return loanAmount;
    }

    public void setLoanAmount(BigDecimal loanAmount) {
        this.loanAmount = loanAmount;
    }

    public BigDecimal getUnpaidLeaveAmount() {
        return unpaidLeaveAmount;
    }

    public void setUnpaidLeaveAmount(BigDecimal unpaidLeaveAmount) {
        this.unpaidLeaveAmount = unpaidLeaveAmount;
    }

    public BigDecimal getAbsenceAmount() {
        return absenceAmount;
    }

    public void setAbsenceAmount(BigDecimal absenceAmount) {
        this.absenceAmount = absenceAmount;
    }

    public BigDecimal getHalfDayAmount() {
        return halfDayAmount;
    }

    public void setHalfDayAmount(BigDecimal halfDayAmount) {
        this.halfDayAmount = halfDayAmount;
    }

    public BigDecimal getGrossSalary() {
        return grossSalary;
    }

    public void setGrossSalary(BigDecimal grossSalary) {
        this.grossSalary = grossSalary;
    }

    public BigDecimal getTotalDeduction() {
        return totalDeduction;
    }

    public void setTotalDeduction(BigDecimal totalDeduction) {
        this.totalDeduction = totalDeduction;
    }

    public BigDecimal getNetSalary() {
        return netSalary;
    }

    public void setNetSalary(BigDecimal netSalary) {
        this.netSalary = netSalary;
    }

    public PayrollStatus getStatus() {
        return status;
    }

    public void setStatus(PayrollStatus status) {
        this.status = status;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(Instant paidAt) {
        this.paidAt = paidAt;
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