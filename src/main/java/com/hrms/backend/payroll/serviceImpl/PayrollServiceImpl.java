package com.hrms.backend.payroll.serviceImpl;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.util.PaginationUtils;
import com.hrms.backend.common.util.PaginationSearchUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.hrms.backend.attendance.entity.AttendanceRecord;
import com.hrms.backend.attendance.enums.AttendanceStatus;
import com.hrms.backend.attendance.repository.AttendanceRepository;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;

import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.employee.repository.EmployeeRepository;

import com.hrms.backend.holiday.entity.Holiday;
import com.hrms.backend.holiday.repository.HolidayRepository;

import com.hrms.backend.identity.entity.User;
import com.hrms.backend.identity.service.AuthorizationService;
import com.hrms.backend.identity.service.UserManagementService;

import com.hrms.backend.leave.entity.LeaveRequest;
import com.hrms.backend.leave.enums.LeaveStatus;
import com.hrms.backend.leave.repository.LeaveRequestRepository;

import com.hrms.backend.timesheet.entity.Timesheet;
import com.hrms.backend.timesheet.enums.TimesheetStatus;
import com.hrms.backend.timesheet.repository.TimesheetRepository;

import com.hrms.backend.payroll.dto.PayrollGenerateRequest;
import com.hrms.backend.payroll.dto.PayrollResponse;
import com.hrms.backend.payroll.entity.EmployeeSalary;
import com.hrms.backend.payroll.entity.PayrollRecord;
import com.hrms.backend.payroll.enums.PayrollStatus;
import com.hrms.backend.payroll.repository.EmployeeSalaryRepository;
import com.hrms.backend.payroll.repository.PayrollRecordRepository;
import com.hrms.backend.payroll.service.PayrollService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PayrollServiceImpl implements PayrollService {

    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("9999999999.99");

    private static final BigDecimal SIXTY =
            BigDecimal.valueOf(60);

    private static final BigDecimal HALF =
            new BigDecimal("0.5");

    private final PayrollRecordRepository payrollRecordRepository;

    private final EmployeeSalaryRepository employeeSalaryRepository;

    private final EmployeeRepository employeeRepository;

    private final AttendanceRepository attendanceRepository;

    private final LeaveRequestRepository leaveRequestRepository;

    private final TimesheetRepository timesheetRepository;

    private final HolidayRepository holidayRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final EntityManager entityManager;

    private final ZoneId attendanceZone;

    private final Set<DayOfWeek> workingDays;

    public PayrollServiceImpl(
            PayrollRecordRepository payrollRecordRepository,
            EmployeeSalaryRepository employeeSalaryRepository,
            EmployeeRepository employeeRepository,
            AttendanceRepository attendanceRepository,
            LeaveRequestRepository leaveRequestRepository,
            TimesheetRepository timesheetRepository,
            HolidayRepository holidayRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,
            EntityManager entityManager,

            @Value("${hrms.attendance.time-zone:Asia/Kolkata}")
            String timeZone,

            @Value("${hrms.attendance.working-days}")
            String configuredWorkingDays) {

        this.payrollRecordRepository = payrollRecordRepository;
        this.employeeSalaryRepository = employeeSalaryRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.timesheetRepository = timesheetRepository;
        this.holidayRepository = holidayRepository;
        this.authorizationService = authorizationService;
        this.userManagementService = userManagementService;
        this.entityManager = entityManager;

        this.attendanceZone = ZoneId.of(timeZone);

        this.workingDays = Arrays.stream(
                        configuredWorkingDays.split(",")
                )
                .map(String::trim)
                .map(DayOfWeek::valueOf)
                .collect(Collectors.toUnmodifiableSet());
    }

    // Generate or recalculate payroll

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PayrollResponse generatePayroll(
            PayrollGenerateRequest request) {

        authorizationService.requirePermission(
                "PAYROLL_GENERATE"
        );

        if (request == null) {

            throw new InvalidRequestException(
                    "Payroll generation request is required."
            );
        }

        LocalDate payrollMonth = normalizePayrollMonth(
                request.payrollMonth()
        );

        validateCompletedMonth(payrollMonth);

        Employee employee = requireEmployeeById(
                request.employeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        validateEmployeeEligibility(
                employee,
                payrollMonth
        );

        PayrollRecord payroll = payrollRecordRepository
                .findByEmployeeIdAndPayrollMonth(
                        employee.getEmployeeId(),
                        payrollMonth
                )
                .orElse(null);

        if (payroll != null) {

            entityManager.refresh(
                    payroll,
                    LockModeType.PESSIMISTIC_WRITE
            );

            if (payroll.getStatus() != PayrollStatus.DRAFT) {

                throw new ResourceConflictException(
                        "Only draft payroll can be recalculated."
                );
            }
        }

        EmployeeSalary salary = requireEmployeeSalary(
                employee.getEmployeeId()
        );

        PayrollRecord calculated = calculatePayroll(
                employee,
                salary,
                payrollMonth,
                request.incentiveAmount(),
                request.taxAmount(),
                request.loanAmount(),
                false
        );

        Instant now = currentInstant();

        if (payroll == null) {

            payroll = new PayrollRecord();

            payroll.setEmployeeId(
                    employee.getEmployeeId()
            );

            payroll.setPayrollMonth(payrollMonth);

            payroll.setCreatedAt(now);
        }

        copyCalculatedAmounts(
                calculated,
                payroll
        );

        payroll.setStatus(PayrollStatus.DRAFT);

        payroll.setPaidAt(null);

        payroll.setUpdatedAt(now);

        return toResponse(
                payrollRecordRepository.save(payroll)
        );
    }

    // Finalize draft payroll

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PayrollResponse processPayroll(
            Integer payrollId) {

        authorizationService.requirePermission(
                "PAYROLL_PROCESS"
        );

        PayrollRecord payroll = requirePayrollById(
                payrollId
        );

        Employee employee = requireEmployeeById(
                payroll.getEmployeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        entityManager.refresh(
                payroll,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (payroll.getStatus() != PayrollStatus.DRAFT) {

            throw new ResourceConflictException(
                    "Only draft payroll can be processed."
            );
        }

        validateCompletedMonth(
                payroll.getPayrollMonth()
        );

        validateEmployeeEligibility(
                employee,
                payroll.getPayrollMonth()
        );

        EmployeeSalary salary = requireEmployeeSalary(
                employee.getEmployeeId()
        );

        PayrollRecord latestCalculation = calculatePayroll(
                employee,
                salary,
                payroll.getPayrollMonth(),
                payroll.getIncentiveAmount(),
                payroll.getTaxAmount(),
                payroll.getLoanAmount(),
                true
        );

        if (!hasSameCalculatedAmounts(
                payroll,
                latestCalculation
        )) {

            throw new ResourceConflictException(
                    "Payroll calculation has changed. "
                            + "Please regenerate the draft payroll "
                            + "before processing."
            );
        }

        payroll.setStatus(
                PayrollStatus.PROCESSED
        );

        payroll.setUpdatedAt(
                currentInstant()
        );

        return toResponse(
                payrollRecordRepository.save(payroll)
        );
    }

    // Record salary payment

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PayrollResponse markPayrollAsPaid(
            Integer payrollId) {

        authorizationService.requirePermission(
                "PAYROLL_MARK_PAID"
        );

        PayrollRecord payroll = requirePayrollById(
                payrollId
        );

        Employee employee = requireEmployeeById(
                payroll.getEmployeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        entityManager.refresh(
                payroll,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (payroll.getStatus() != PayrollStatus.PROCESSED) {

            throw new ResourceConflictException(
                    "Only processed payroll can be marked as paid."
            );
        }

        Instant now = currentInstant();

        payroll.setStatus(PayrollStatus.PAID);

        payroll.setPaidAt(now);

        payroll.setUpdatedAt(now);

        return toResponse(
                payrollRecordRepository.save(payroll)
        );
    }

    // Retrieve payroll by ID

    @Override
    @Transactional(readOnly = true)
    public PayrollResponse getPayrollById(
            Integer payrollId) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_ALL"
        );

        return toResponse(
                requirePayrollById(payrollId)
        );
    }

    // Retrieve monthly payroll

    @Override
    @Transactional(readOnly = true)
    public List<PayrollResponse> getMonthlyPayroll(
            LocalDate payrollMonth,
            PayrollStatus status) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_ALL"
        );

        LocalDate normalizedMonth =
                normalizePayrollMonth(payrollMonth);

        List<PayrollRecord> records;

        if (status == null) {

            records = payrollRecordRepository
                    .findByPayrollMonthOrderByEmployeeIdAsc(
                            normalizedMonth
                    );

        } else {

            records = payrollRecordRepository
                    .findByPayrollMonthAndStatusOrderByEmployeeIdAsc(
                            normalizedMonth,
                            status
                    );
        }

        return records.stream()
                .map(this::toResponse)
                .toList();
    }

    // Retrieve employee payroll history

    @Override
    @Transactional(readOnly = true)
    public List<PayrollResponse> getEmployeePayrollHistory(
            Integer employeeId) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_ALL"
        );

        requireEmployeeById(employeeId);

        return payrollRecordRepository
                .findByEmployeeIdOrderByPayrollMonthDesc(
                        employeeId
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Retrieve authenticated employee payroll history

    @Override
    @Transactional(readOnly = true)
    public List<PayrollResponse> getMyPayrollHistory() {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee();

        return payrollRecordRepository
                .findByEmployeeIdAndStatusInOrderByPayrollMonthDesc(
                        employee.getEmployeeId(),
                        List.of(
                                PayrollStatus.PROCESSED,
                                PayrollStatus.PAID
                        )
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Core payroll calculation

    private PayrollRecord calculatePayroll(
            Employee employee,
            EmployeeSalary salary,
            LocalDate payrollMonth,
            BigDecimal incentiveAmount,
            BigDecimal taxAmount,
            BigDecimal loanAmount,
            boolean finalizing) {

        validateAmount(
                incentiveAmount,
                "Incentive amount"
        );

        validateAmount(
                taxAmount,
                "Tax amount"
        );

        validateAmount(
                loanAmount,
                "Loan amount"
        );

        validateSalaryStructure(salary);

        LocalDate monthStart =
                payrollMonth.withDayOfMonth(1);

        LocalDate monthEnd =
                YearMonth.from(payrollMonth).atEndOfMonth();

        LocalDate eligibleStart =
                employee.getJoiningDate().isAfter(monthStart)
                        ? employee.getJoiningDate()
                        : monthStart;

        Set<LocalDate> holidayDates = holidayRepository
                .findByHolidayDateBetweenOrderByHolidayDateAsc(
                        monthStart,
                        monthEnd
                )
                .stream()
                .map(Holiday::getHolidayDate)
                .collect(Collectors.toSet());

        List<LocalDate> companyWorkingDates = monthStart
                .datesUntil(monthEnd.plusDays(1))
                .filter(date ->
                        workingDays.contains(
                                date.getDayOfWeek()
                        )
                )
                .filter(date ->
                        !holidayDates.contains(date)
                )
                .toList();

        int totalWorkingDays =
                companyWorkingDates.size();

        if (totalWorkingDays == 0) {

            throw new ResourceConflictException(
                    "No working days were found "
                            + "for the selected payroll month."
            );
        }

        List<LocalDate> eligibleWorkingDates =
                companyWorkingDates.stream()
                        .filter(date ->
                                !date.isBefore(eligibleStart)
                        )
                        .toList();

        int eligibleWorkingDays =
                eligibleWorkingDates.size();

        if (eligibleWorkingDays == 0) {

            throw new ResourceConflictException(
                    "The employee has no eligible working days "
                            + "in the selected payroll month."
            );
        }

        List<AttendanceRecord> attendanceRecords =
                attendanceRepository
                        .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                                employee.getEmployeeId(),
                                eligibleStart,
                                monthEnd
                        );

        Map<LocalDate, AttendanceRecord> attendanceByDate =
                new HashMap<>();

        for (AttendanceRecord attendance
                : attendanceRecords) {

            if (attendance.getStatus()
                    == AttendanceStatus.PENDING) {

                throw new ResourceConflictException(
                        "Incomplete attendance was found for "
                                + attendance.getAttendanceDate()
                );
            }

            AttendanceRecord previous =
                    attendanceByDate.put(
                            attendance.getAttendanceDate(),
                            attendance
                    );

            if (previous != null) {

                throw new ResourceConflictException(
                        "Duplicate attendance records were found."
                );
            }
        }

        List<LeaveRequest> leaveRequests =
                leaveRequestRepository
                        .findByEmployeeIdOrderByStartDateDesc(
                                employee.getEmployeeId()
                        )
                        .stream()
                        .filter(leave ->
                                !leave.getStartDate()
                                        .isAfter(monthEnd)

                                        && !leave.getEndDate()
                                        .isBefore(eligibleStart)
                        )
                        .toList();

        int unpaidLeaveDays = 0;

        int absenceDays = 0;

        int halfDays = 0;

        for (LocalDate date : eligibleWorkingDates) {

            AttendanceRecord attendance =
                    attendanceByDate.get(date);

            if (attendance == null) {

                throw new ResourceConflictException(
                        "Attendance record is missing for "
                                + date
                );
            }

            List<LeaveRequest> approvedLeaves =
                    leaveRequests.stream()
                            .filter(leave ->
                                    leave.getStatus()
                                            == LeaveStatus.APPROVED
                            )
                            .filter(leave ->
                                    isLeaveDate(leave, date)
                            )
                            .toList();

            if (approvedLeaves.size() > 1) {

                throw new ResourceConflictException(
                        "Multiple approved leave requests "
                                + "were found for " + date
                );
            }

            boolean pendingLeave = leaveRequests.stream()
                    .anyMatch(leave ->

                            leave.getStatus()
                                    == LeaveStatus.PENDING

                                    && isLeaveDate(leave, date)
                    );

            if (finalizing && pendingLeave) {

                throw new ResourceConflictException(
                        "Pending leave must be reviewed "
                                + "before processing payroll: "
                                + date
                );
            }

            if (!approvedLeaves.isEmpty()) {

                LeaveRequest approvedLeave =
                        approvedLeaves.getFirst();

                validateApprovedLeaveAttendance(
                        attendance
                );

                Boolean paid =
                        approvedLeave.getLeaveType()
                                .getPaid();

                if (paid == null) {

                    throw new ResourceConflictException(
                            "Leave payment classification "
                                    + "is missing for " + date
                    );
                }

                if (!paid) {

                    unpaidLeaveDays++;
                }

                continue;
            }

            switch (attendance.getStatus()) {

                case PRESENT, LATE -> {
                    // Full-day salary.
                }

                case HALF_DAY -> halfDays++;

                case ABSENT -> absenceDays++;

                case ON_LEAVE -> {

                    throw new ResourceConflictException(
                            "No matching approved leave "
                                    + "was found for " + date
                    );
                }

                case PENDING -> {

                    throw new ResourceConflictException(
                            "Attendance is incomplete for "
                                    + date
                    );
                }

                default -> {

                    throw new ResourceConflictException(
                            "Unsupported attendance status "
                                    + "for " + date
                    );
                }
            }
        }

        long approvedOvertimeMinutes =
                calculateApprovedOvertimeMinutes(
                        employee.getEmployeeId(),
                        eligibleStart,
                        monthEnd,
                        attendanceByDate,
                        finalizing
                );

        BigDecimal monthlyFixedGross =
                salary.getBasicSalary()
                        .add(salary.getAllowanceAmount());

        BigDecimal basicSalary = prorateAmount(
                salary.getBasicSalary(),
                eligibleWorkingDays,
                totalWorkingDays
        );

        BigDecimal allowanceAmount = prorateAmount(
                salary.getAllowanceAmount(),
                eligibleWorkingDays,
                totalWorkingDays
        );

        BigDecimal eligibleFixedGross =
                basicSalary.add(allowanceAmount);

        BigDecimal unpaidLeaveAmount =
                calculateDayDeduction(
                        monthlyFixedGross,
                        BigDecimal.valueOf(unpaidLeaveDays),
                        totalWorkingDays
                );

        BigDecimal absenceAmount =
                calculateDayDeduction(
                        monthlyFixedGross,
                        BigDecimal.valueOf(absenceDays),
                        totalWorkingDays
                );

        BigDecimal halfDayAmount =
                calculateDayDeduction(
                        monthlyFixedGross,
                        BigDecimal.valueOf(halfDays)
                                .multiply(HALF),
                        totalWorkingDays
                );

        // Prevent rounding differences from deducting
        // more than the eligible fixed gross salary.

        unpaidLeaveAmount = unpaidLeaveAmount.min(
                eligibleFixedGross
        );

        absenceAmount = absenceAmount.min(
                eligibleFixedGross.subtract(
                        unpaidLeaveAmount
                )
        );

        halfDayAmount = halfDayAmount.min(
                eligibleFixedGross
                        .subtract(unpaidLeaveAmount)
                        .subtract(absenceAmount)
        );

        BigDecimal overtimeAmount =
                BigDecimal.valueOf(approvedOvertimeMinutes)
                        .multiply(salary.getOvertimeRate())
                        .divide(
                                SIXTY,
                                2,
                                RoundingMode.HALF_UP
                        );

        BigDecimal pfAmount =
                money(salary.getPfAmount());

        BigDecimal insuranceAmount =
                money(salary.getInsuranceAmount());

        incentiveAmount = money(incentiveAmount);

        taxAmount = money(taxAmount);

        loanAmount = money(loanAmount);

        BigDecimal grossSalary = basicSalary
                .add(allowanceAmount)
                .add(incentiveAmount)
                .add(overtimeAmount);

        BigDecimal totalDeduction = taxAmount
                .add(pfAmount)
                .add(insuranceAmount)
                .add(loanAmount)
                .add(unpaidLeaveAmount)
                .add(absenceAmount)
                .add(halfDayAmount);

        BigDecimal netSalary =
                grossSalary.subtract(totalDeduction);

        validateAmount(
                grossSalary,
                "Gross salary"
        );

        validateAmount(
                totalDeduction,
                "Total deduction"
        );

        validateAmount(
                overtimeAmount,
                "Overtime amount"
        );

        if (netSalary.compareTo(BigDecimal.ZERO) < 0) {

            throw new ResourceConflictException(
                    "Total deductions cannot exceed gross salary."
            );
        }

        validateAmount(
                netSalary,
                "Net salary"
        );

        PayrollRecord calculated =
                new PayrollRecord();

        calculated.setBasicSalary(basicSalary);

        calculated.setAllowanceAmount(allowanceAmount);

        calculated.setIncentiveAmount(incentiveAmount);

        calculated.setOvertimeAmount(overtimeAmount);

        calculated.setTaxAmount(taxAmount);

        calculated.setPfAmount(pfAmount);

        calculated.setInsuranceAmount(insuranceAmount);

        calculated.setLoanAmount(loanAmount);

        calculated.setUnpaidLeaveAmount(unpaidLeaveAmount);

        calculated.setAbsenceAmount(absenceAmount);

        calculated.setHalfDayAmount(halfDayAmount);

        calculated.setGrossSalary(grossSalary);

        calculated.setTotalDeduction(totalDeduction);

        calculated.setNetSalary(netSalary);

        return calculated;
    }

    // Calculate approved overtime

    private long calculateApprovedOvertimeMinutes(
            Integer employeeId,
            LocalDate startDate,
            LocalDate endDate,
            Map<LocalDate, AttendanceRecord> attendanceByDate,
            boolean finalizing) {

        List<Timesheet> timesheets = timesheetRepository
                .findByAttendance_EmployeeIdOrderByAttendance_AttendanceDateDesc(
                        employeeId
                );

        long approvedMinutes = 0;

        for (Timesheet timesheet : timesheets) {

            LocalDate workDate = timesheet
                    .getAttendance()
                    .getAttendanceDate();

            if (workDate.isBefore(startDate)
                    || workDate.isAfter(endDate)) {

                continue;
            }

            Integer requestedOvertime =
                    timesheet.getOvertimeMinutes();

            if (requestedOvertime == null
                    || requestedOvertime < 0) {

                throw new ResourceConflictException(
                        "Invalid timesheet overtime for "
                                + workDate
                );
            }

            if (timesheet.getStatus()
                    == TimesheetStatus.PENDING

                    && requestedOvertime > 0

                    && finalizing) {

                throw new ResourceConflictException(
                        "Pending overtime must be reviewed "
                                + "before processing payroll: "
                                + workDate
                );
            }

            if (timesheet.getStatus()
                    != TimesheetStatus.APPROVED) {

                continue;
            }

            AttendanceRecord attendance =
                    attendanceByDate.get(workDate);

            if (attendance == null

                    || attendance.getCheckIn() == null

                    || attendance.getCheckOut() == null

                    || attendance.getWorkedMinutes() == null

                    || attendance.getWorkedMinutes() <= 0

                    || attendance.getStatus()
                    == AttendanceStatus.ON_LEAVE

                    || attendance.getStatus()
                    == AttendanceStatus.PENDING) {

                throw new ResourceConflictException(
                        "Approved timesheet has invalid attendance "
                                + "for " + workDate
                );
            }

            Integer actualOvertime =
                    attendance.getOvertimeMinutes();

            if (actualOvertime == null

                    || actualOvertime < 0

                    || requestedOvertime > actualOvertime

                    || requestedOvertime
                    > attendance.getWorkedMinutes()) {

                throw new ResourceConflictException(
                        "Approved overtime exceeds valid "
                                + "attendance overtime for "
                                + workDate
                );
            }

            approvedMinutes += requestedOvertime;
        }

        return approvedMinutes;
    }

    // Validate approved leave against attendance

    private void validateApprovedLeaveAttendance(
            AttendanceRecord attendance) {

        boolean validLeaveStatus =

                attendance.getStatus()
                        == AttendanceStatus.ON_LEAVE

                        || attendance.getStatus()
                        == AttendanceStatus.ABSENT;

        boolean noRecordedWork =

                attendance.getCheckIn() == null

                        && attendance.getCheckOut() == null

                        && (attendance.getWorkedMinutes() == null

                        || attendance.getWorkedMinutes() == 0);

        if (!validLeaveStatus || !noRecordedWork) {

            throw new ResourceConflictException(
                    "Approved leave conflicts with attendance "
                            + "recorded for "
                            + attendance.getAttendanceDate()
            );
        }
    }

    private boolean isLeaveDate(
            LeaveRequest leave,
            LocalDate date) {

        return !date.isBefore(
                leave.getStartDate()
        )

                && !date.isAfter(
                leave.getEndDate()
        );
    }

    // Prorate salary for joining month

    private BigDecimal prorateAmount(
            BigDecimal monthlyAmount,
            int eligibleWorkingDays,
            int totalWorkingDays) {

        return monthlyAmount
                .multiply(
                        BigDecimal.valueOf(eligibleWorkingDays)
                )
                .divide(
                        BigDecimal.valueOf(totalWorkingDays),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    // Calculate absence and leave deductions

    private BigDecimal calculateDayDeduction(
            BigDecimal monthlyFixedGross,
            BigDecimal deductionDays,
            int totalWorkingDays) {

        return monthlyFixedGross
                .multiply(deductionDays)
                .divide(
                        BigDecimal.valueOf(totalWorkingDays),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    // Copy calculated amounts to the persistent record

    private void copyCalculatedAmounts(
            PayrollRecord source,
            PayrollRecord target) {

        target.setBasicSalary(
                source.getBasicSalary()
        );

        target.setAllowanceAmount(
                source.getAllowanceAmount()
        );

        target.setIncentiveAmount(
                source.getIncentiveAmount()
        );

        target.setOvertimeAmount(
                source.getOvertimeAmount()
        );

        target.setTaxAmount(
                source.getTaxAmount()
        );

        target.setPfAmount(
                source.getPfAmount()
        );

        target.setInsuranceAmount(
                source.getInsuranceAmount()
        );

        target.setLoanAmount(
                source.getLoanAmount()
        );

        target.setUnpaidLeaveAmount(
                source.getUnpaidLeaveAmount()
        );

        target.setAbsenceAmount(
                source.getAbsenceAmount()
        );

        target.setHalfDayAmount(
                source.getHalfDayAmount()
        );

        target.setGrossSalary(
                source.getGrossSalary()
        );

        target.setTotalDeduction(
                source.getTotalDeduction()
        );

        target.setNetSalary(
                source.getNetSalary()
        );
    }

    // Compare draft payroll with latest calculations

    private boolean hasSameCalculatedAmounts(
            PayrollRecord first,
            PayrollRecord second) {

        return sameAmount(
                first.getBasicSalary(),
                second.getBasicSalary()
        )

                && sameAmount(
                first.getAllowanceAmount(),
                second.getAllowanceAmount()
        )

                && sameAmount(
                first.getIncentiveAmount(),
                second.getIncentiveAmount()
        )

                && sameAmount(
                first.getOvertimeAmount(),
                second.getOvertimeAmount()
        )

                && sameAmount(
                first.getTaxAmount(),
                second.getTaxAmount()
        )

                && sameAmount(
                first.getPfAmount(),
                second.getPfAmount()
        )

                && sameAmount(
                first.getInsuranceAmount(),
                second.getInsuranceAmount()
        )

                && sameAmount(
                first.getLoanAmount(),
                second.getLoanAmount()
        )

                && sameAmount(
                first.getUnpaidLeaveAmount(),
                second.getUnpaidLeaveAmount()
        )

                && sameAmount(
                first.getAbsenceAmount(),
                second.getAbsenceAmount()
        )

                && sameAmount(
                first.getHalfDayAmount(),
                second.getHalfDayAmount()
        )

                && sameAmount(
                first.getGrossSalary(),
                second.getGrossSalary()
        )

                && sameAmount(
                first.getTotalDeduction(),
                second.getTotalDeduction()
        )

                && sameAmount(
                first.getNetSalary(),
                second.getNetSalary()
        );
    }

    private boolean sameAmount(
            BigDecimal first,
            BigDecimal second) {

        return first != null

                && second != null

                && first.compareTo(second) == 0;
    }

    // Employee eligibility

    private void validateEmployeeEligibility(
            Employee employee,
            LocalDate payrollMonth) {

        if (employee.getStatus()
                != EmployeeStatus.ACTIVE) {

            throw new ResourceConflictException(
                    "Payroll can be generated or processed "
                            + "only for active employees."
            );
        }

        if (employee.getJoiningDate() == null) {

            throw new ResourceConflictException(
                    "Employee joining date is missing."
            );
        }

        LocalDate monthEnd =
                YearMonth.from(payrollMonth).atEndOfMonth();

        if (employee.getJoiningDate()
                .isAfter(monthEnd)) {

            throw new InvalidRequestException(
                    "Payroll month cannot be before "
                            + "the employee's joining month."
            );
        }
    }

    // Validate salary structure

    private void validateSalaryStructure(
            EmployeeSalary salary) {

        validateAmount(
                salary.getBasicSalary(),
                "Basic salary"
        );

        if (salary.getBasicSalary()
                .compareTo(BigDecimal.ZERO) <= 0) {

            throw new InvalidRequestException(
                    "Basic salary must be greater than zero."
            );
        }

        validateAmount(
                salary.getAllowanceAmount(),
                "Allowance amount"
        );

        validateAmount(
                salary.getPfAmount(),
                "PF amount"
        );

        validateAmount(
                salary.getInsuranceAmount(),
                "Insurance amount"
        );

        validateAmount(
                salary.getOvertimeRate(),
                "Overtime rate"
        );

        BigDecimal fixedGross =
                salary.getBasicSalary()
                        .add(salary.getAllowanceAmount());

        validateAmount(
                fixedGross,
                "Fixed gross salary"
        );

        if (salary.getPfAmount()
                .add(salary.getInsuranceAmount())
                .compareTo(fixedGross) > 0) {

            throw new InvalidRequestException(
                    "Fixed deductions exceed fixed gross salary."
            );
        }
    }

    // Normalize payroll month

    private LocalDate normalizePayrollMonth(
            LocalDate payrollMonth) {

        if (payrollMonth == null) {

            throw new InvalidRequestException(
                    "Payroll month is required."
            );
        }

        if (payrollMonth.getYear() < 1900
                || payrollMonth.getYear() > 9999) {

            throw new InvalidRequestException(
                    "Invalid payroll year."
            );
        }

        return payrollMonth.withDayOfMonth(1);
    }

    // Only completed months are allowed

    private void validateCompletedMonth(
            LocalDate payrollMonth) {

        YearMonth requestedMonth =
                YearMonth.from(payrollMonth);

        YearMonth currentMonth =
                YearMonth.now(attendanceZone);

        if (!requestedMonth.isBefore(currentMonth)) {

            throw new InvalidRequestException(
                    "Payroll can be generated or processed "
                            + "only for completed months."
            );
        }
    }

    // Validate monetary amount

    private void validateAmount(
            BigDecimal amount,
            String fieldName) {

        if (amount == null) {

            throw new InvalidRequestException(
                    fieldName + " is required."
            );
        }

        if (amount.compareTo(BigDecimal.ZERO) < 0) {

            throw new InvalidRequestException(
                    fieldName + " cannot be negative."
            );
        }

        if (amount.scale() > 2) {

            throw new InvalidRequestException(
                    fieldName + " cannot contain "
                            + "more than two decimal places."
            );
        }

        if (amount.compareTo(MAX_AMOUNT) > 0) {

            throw new InvalidRequestException(
                    fieldName + " exceeds "
                            + "the maximum supported amount."
            );
        }
    }

    private BigDecimal money(
            BigDecimal amount) {

        return amount.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private Instant currentInstant() {

        return Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);
    }

    // Retrieve employee

    private Employee requireEmployeeById(
            Integer employeeId) {

        if (employeeId == null || employeeId <= 0) {

            throw new InvalidRequestException(
                    "A valid employee ID is required."
            );
        }

        return employeeRepository
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee was not found."
                        )
                );
    }

    // Retrieve employee salary structure

    private EmployeeSalary requireEmployeeSalary(
            Integer employeeId) {

        return employeeSalaryRepository
                .findByEmployeeId(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Salary structure was not found "
                                        + "for this employee."
                        )
                );
    }

    // Retrieve payroll record

    private PayrollRecord requirePayrollById(
            Integer payrollId) {

        if (payrollId == null || payrollId <= 0) {

            throw new InvalidRequestException(
                    "A valid payroll ID is required."
            );
        }

        return payrollRecordRepository
                .findById(payrollId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payroll record was not found."
                        )
                );
    }

    // Retrieve authenticated employee

    private Employee requireCurrentEmployee() {

        Integer userId =
                authorizationService.getCurrentUserId();

        User user = userManagementService
                .getUserById(userId);

        Employee employee = user.getEmployee();

        if (employee == null) {

            throw new AccessDeniedException(
                    "No employee profile is associated "
                            + "with this user."
            );
        }

        if (employee.getStatus()
                != EmployeeStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Employee profile is not active."
            );
        }

        return employee;
    }

    // Convert entity into response DTO

    private PayrollResponse toResponse(
            PayrollRecord payroll) {

        return new PayrollResponse(

                payroll.getPayrollId(),

                payroll.getEmployeeId(),

                payroll.getPayrollMonth(),

                payroll.getBasicSalary(),

                payroll.getAllowanceAmount(),

                payroll.getIncentiveAmount(),

                payroll.getOvertimeAmount(),

                payroll.getTaxAmount(),

                payroll.getPfAmount(),

                payroll.getInsuranceAmount(),

                payroll.getLoanAmount(),

                payroll.getUnpaidLeaveAmount(),

                payroll.getAbsenceAmount(),

                payroll.getHalfDayAmount(),

                payroll.getGrossSalary(),

                payroll.getTotalDeduction(),

                payroll.getNetSalary(),

                payroll.getStatus(),

                payroll.getPaidAt(),

                payroll.getCreatedAt(),

                payroll.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PayrollResponse> getMonthlyPayrollPaginated(
            LocalDate payrollMonth,
            PayrollStatus status, PaginationRequestDto paginationRequest, String search) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_ALL"
        );

        LocalDate normalizedMonth =
                normalizePayrollMonth(payrollMonth);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "employeeId", "payrollId"));

        return payrollRecordRepository.searchPaginated(normalizedMonth, status,
                PaginationSearchUtils.containsPattern(search),
                authorizationService.hasPermission("EMPLOYEE_VIEW"), pageable)
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PayrollResponse> getEmployeePayrollHistoryPaginated(
            Integer employeeId, PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_ALL"
        );

        requireEmployeeById(employeeId);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "payrollId"));

        return payrollRecordRepository
                .findByEmployeeIdOrderByPayrollMonthDesc(
                        employeeId, pageable
                )
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PayrollResponse> getMyPayrollHistoryPaginated(PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "PAYROLL_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee();

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "payrollId"));

        return payrollRecordRepository
                .findByEmployeeIdAndStatusInOrderByPayrollMonthDesc(
                        employee.getEmployeeId(),
                        List.of(
                                PayrollStatus.PROCESSED,
                                PayrollStatus.PAID
                        ), pageable
                )
                .map(this::toResponse);
    }
}
