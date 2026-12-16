package com.hrms.backend.leave.serviceImpl;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.util.PaginationUtils;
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

import com.hrms.backend.leave.dto.LeaveApplyRequest;
import com.hrms.backend.leave.dto.LeaveRequestResponse;

import com.hrms.backend.leave.entity.LeaveBalance;
import com.hrms.backend.leave.entity.LeaveRequest;
import com.hrms.backend.leave.entity.LeaveType;

import com.hrms.backend.leave.enums.LeaveStatus;

import com.hrms.backend.leave.repository.LeaveBalanceRepository;
import com.hrms.backend.leave.repository.LeaveRequestRepository;
import com.hrms.backend.leave.repository.LeaveTypeRepository;

import com.hrms.backend.leave.service.LeaveRequestService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LeaveRequestServiceImpl implements LeaveRequestService {

    private static final int MAX_REASON_LENGTH = 500;

    private static final int MAX_REMARKS_LENGTH = 500;

    private final LeaveRequestRepository leaveRequestRepository;

    private final LeaveTypeRepository leaveTypeRepository;

    private final LeaveBalanceRepository leaveBalanceRepository;

    private final EmployeeRepository employeeRepository;

    private final HolidayRepository holidayRepository;

    private final AttendanceRepository attendanceRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final EntityManager entityManager;

    private final ZoneId attendanceZone;

    private final Set<DayOfWeek> workingDays;

    public LeaveRequestServiceImpl(
            LeaveRequestRepository leaveRequestRepository,
            LeaveTypeRepository leaveTypeRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            EmployeeRepository employeeRepository,
            HolidayRepository holidayRepository,
            AttendanceRepository attendanceRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,
            EntityManager entityManager,

            @Value("${hrms.attendance.time-zone:Asia/Kolkata}")
            String timeZone,

            @Value("${hrms.attendance.working-days}")
            String configuredWorkingDays) {

        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.employeeRepository = employeeRepository;
        this.holidayRepository = holidayRepository;
        this.attendanceRepository = attendanceRepository;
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

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveRequestResponse applyLeave(
            LeaveApplyRequest request) {

        authorizationService.requirePermission(
                "LEAVE_APPLY"
        );

        Employee employee = requireCurrentEmployee(true);

        if (request == null) {

            throw new InvalidRequestException(
                    "Leave application is required."
            );
        }

        LocalDate startDate = request.startDate();

        LocalDate endDate = request.endDate();

        validateDateRange(
                startDate,
                endDate,
                employee
        );

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        LocalDate today = now.atZone(attendanceZone)
                .toLocalDate();

        if (startDate.isBefore(today)) {

            throw new InvalidRequestException(
                    "Leave cannot be applied for past dates."
            );
        }

        String reason = normalizeReason(
                request.reason()
        );

        LeaveType leaveType = requireLeaveTypeById(
                request.leaveTypeId()
        );

        entityManager.refresh(
                leaveType,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (!Boolean.TRUE.equals(leaveType.getActive())) {

            throw new ResourceConflictException(
                    "Leave type is inactive."
            );
        }

        Set<LocalDate> leaveDates = calculateWorkingDates(
                startDate,
                endDate
        );

        int totalDays = leaveDates.size();

        if (totalDays == 0) {

            throw new InvalidRequestException(
                    "Leave application must contain "
                            + "at least one working day."
            );
        }

        boolean overlappingLeave = leaveRequestRepository
                .existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employee.getEmployeeId(),
                        List.of(
                                LeaveStatus.PENDING,
                                LeaveStatus.APPROVED
                        ),
                        endDate,
                        startDate
                );

        if (overlappingLeave) {

            throw new ResourceConflictException(
                    "An overlapping pending or approved "
                            + "leave application already exists."
            );
        }

        validateAttendanceRecords(
                employee.getEmployeeId(),
                startDate,
                endDate,
                leaveDates
        );

        if (Boolean.TRUE.equals(leaveType.getPaid())) {

            LeaveBalance leaveBalance = requireLeaveBalance(
                    employee.getEmployeeId(),
                    leaveType.getLeaveTypeId(),
                    startDate.getYear()
            );

            validateAvailableBalance(
                    leaveBalance,
                    totalDays
            );
        }

        LeaveRequest leaveRequest = new LeaveRequest();

        leaveRequest.setEmployeeId(
                employee.getEmployeeId()
        );

        leaveRequest.setLeaveType(leaveType);

        leaveRequest.setStartDate(startDate);

        leaveRequest.setEndDate(endDate);

        leaveRequest.setTotalDays(totalDays);

        leaveRequest.setReason(reason);

        leaveRequest.setStatus(LeaveStatus.PENDING);

        leaveRequest.setReviewedBy(null);

        leaveRequest.setReviewedAt(null);

        leaveRequest.setReviewRemarks(null);

        leaveRequest.setCreatedAt(now);

        leaveRequest.setUpdatedAt(now);

        return toResponse(
                leaveRequestRepository.save(leaveRequest)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> getMyLeaveRequests() {

        authorizationService.requirePermission(
                "LEAVE_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee(false);

        return leaveRequestRepository
                .findByEmployeeIdOrderByStartDateDesc(
                        employee.getEmployeeId()
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> getPendingTeamLeaveRequests() {

        authorizationService.requirePermission(
                "LEAVE_REVIEW_TEAM"
        );

        Employee manager = requireCurrentEmployee(false);

        return leaveRequestRepository
                .findTeamLeaveRequestsByStatus(
                        manager.getEmployeeId(),
                        LeaveStatus.PENDING
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveRequestResponse approveLeave(
            Integer leaveRequestId,
            String reviewRemarks) {

        return reviewLeave(
                leaveRequestId,
                reviewRemarks,
                LeaveStatus.APPROVED
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveRequestResponse rejectLeave(
            Integer leaveRequestId,
            String reviewRemarks) {

        return reviewLeave(
                leaveRequestId,
                reviewRemarks,
                LeaveStatus.REJECTED
        );
    }

    private LeaveRequestResponse reviewLeave(
            Integer leaveRequestId,
            String reviewRemarks,
            LeaveStatus decision) {

        authorizationService.requirePermission(
                "LEAVE_REVIEW_TEAM"
        );

        Employee manager = requireCurrentEmployee(false);

        LeaveRequest leaveRequest = requireLeaveRequestById(
                leaveRequestId
        );

        Employee employee = requireEmployeeById(
                leaveRequest.getEmployeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (manager.getEmployeeId()
                .equals(employee.getEmployeeId())

                || !manager.getEmployeeId()
                .equals(employee.getManagerId())) {

            throw new AccessDeniedException(
                    "You can review leave only for "
                            + "your direct reporting employees."
            );
        }

        LeaveType leaveType = leaveRequest.getLeaveType();

        entityManager.refresh(
                leaveType,
                LockModeType.PESSIMISTIC_WRITE
        );

        entityManager.refresh(
                leaveRequest,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (leaveRequest.getStatus()
                != LeaveStatus.PENDING) {

            throw new ResourceConflictException(
                    "Only pending leave applications "
                            + "can be reviewed."
            );
        }

        String normalizedRemarks = normalizeReviewRemarks(
                reviewRemarks,
                decision
        );

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        if (decision == LeaveStatus.APPROVED) {

            if (employee.getStatus()
                    != EmployeeStatus.ACTIVE) {

                throw new ResourceConflictException(
                        "Leave cannot be approved "
                                + "for an inactive employee."
                );
            }

            validateDateRange(
                    leaveRequest.getStartDate(),
                    leaveRequest.getEndDate(),
                    employee
            );

            Set<LocalDate> leaveDates = calculateWorkingDates(
                    leaveRequest.getStartDate(),
                    leaveRequest.getEndDate()
            );

            if (leaveDates.isEmpty()
                    || leaveDates.size()
                    != leaveRequest.getTotalDays()) {

                throw new ResourceConflictException(
                        "The working-day calendar has changed. "
                                + "A new leave application is required."
                );
            }

            List<AttendanceRecord> absenceRecords =
                    validateAttendanceRecords(
                            employee.getEmployeeId(),
                            leaveRequest.getStartDate(),
                            leaveRequest.getEndDate(),
                            leaveDates
                    );

            if (Boolean.TRUE.equals(leaveType.getPaid())) {

                LeaveBalance leaveBalance =
                        requireLeaveBalance(
                                employee.getEmployeeId(),
                                leaveType.getLeaveTypeId(),
                                leaveRequest.getStartDate()
                                        .getYear()
                        );

                validateAvailableBalance(
                        leaveBalance,
                        leaveRequest.getTotalDays()
                );

                leaveBalance.setUsedDays(
                        leaveBalance.getUsedDays()
                                + leaveRequest.getTotalDays()
                );

                leaveBalance.setUpdatedAt(now);

                leaveBalanceRepository.save(leaveBalance);
            }

            for (AttendanceRecord attendance
                    : absenceRecords) {

                attendance.setStatus(
                        AttendanceStatus.ON_LEAVE
                );

                attendance.setUpdatedAt(now);

                attendanceRepository.save(attendance);
            }
        }

        leaveRequest.setStatus(decision);

        leaveRequest.setReviewedBy(
                manager.getEmployeeId()
        );

        leaveRequest.setReviewedAt(now);

        leaveRequest.setReviewRemarks(
                normalizedRemarks
        );

        leaveRequest.setUpdatedAt(now);

        return toResponse(
                leaveRequestRepository.save(leaveRequest)
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveRequestResponse cancelLeave(
            Integer leaveRequestId) {

        authorizationService.requirePermission(
                "LEAVE_CANCEL_SELF"
        );

        Employee employee = requireCurrentEmployee(true);

        LeaveRequest leaveRequest = requireLeaveRequestById(
                leaveRequestId
        );

        if (!employee.getEmployeeId()
                .equals(leaveRequest.getEmployeeId())) {

            throw new AccessDeniedException(
                    "You can cancel only your own "
                            + "leave applications."
            );
        }

        entityManager.refresh(
                leaveRequest,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (leaveRequest.getStatus()
                != LeaveStatus.PENDING) {

            throw new ResourceConflictException(
                    "Only pending leave applications "
                            + "can be canceled."
            );
        }

        leaveRequest.setStatus(
                LeaveStatus.CANCELED
        );

        leaveRequest.setUpdatedAt(
                Instant.now()
                        .truncatedTo(ChronoUnit.SECONDS)
        );

        return toResponse(
                leaveRequestRepository.save(leaveRequest)
        );
    }

    private Set<LocalDate> calculateWorkingDates(
            LocalDate startDate,
            LocalDate endDate) {

        Set<LocalDate> holidayDates = holidayRepository
                .findByHolidayDateBetweenOrderByHolidayDateAsc(
                        startDate,
                        endDate
                )
                .stream()
                .map(Holiday::getHolidayDate)
                .collect(Collectors.toSet());

        return startDate
                .datesUntil(endDate.plusDays(1))
                .filter(date ->
                        workingDays.contains(
                                date.getDayOfWeek()
                        )
                )
                .filter(date ->
                        !holidayDates.contains(date)
                )
                .collect(Collectors.toSet());
    }

    private List<AttendanceRecord> validateAttendanceRecords(
            Integer employeeId,
            LocalDate startDate,
            LocalDate endDate,
            Set<LocalDate> leaveDates) {

        List<AttendanceRecord> records =
                attendanceRepository
                        .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                                employeeId,
                                startDate,
                                endDate
                        )
                        .stream()
                        .filter(attendance ->
                                leaveDates.contains(
                                        attendance.getAttendanceDate()
                                )
                        )
                        .toList();

        for (AttendanceRecord attendance : records) {

            boolean automaticAbsence =
                    attendance.getStatus()
                            == AttendanceStatus.ABSENT

                            && attendance.getCheckIn() == null

                            && attendance.getCheckOut() == null

                            && (attendance.getWorkedMinutes() == null
                            || attendance.getWorkedMinutes() == 0);

            if (!automaticAbsence) {

                throw new ResourceConflictException(
                        "Attendance has already been recorded for "
                                + attendance.getAttendanceDate()
                                + ". Leave cannot be approved "
                                + "for a date with recorded work "
                                + "or conflicting attendance."
                );
            }
        }

        return records;
    }

    private void validateDateRange(
            LocalDate startDate,
            LocalDate endDate,
            Employee employee) {

        if (startDate == null || endDate == null) {

            throw new InvalidRequestException(
                    "Start date and end date are required."
            );
        }

        if (startDate.isAfter(endDate)) {

            throw new InvalidRequestException(
                    "Start date cannot be after end date."
            );
        }

        if (startDate.getYear() < 1900
                || endDate.getYear() > 9999) {

            throw new InvalidRequestException(
                    "Leave dates are outside the supported range."
            );
        }

        if (startDate.getYear() != endDate.getYear()) {

            throw new InvalidRequestException(
                    "Leave must belong to a single calendar year."
            );
        }

        if (startDate.isBefore(employee.getJoiningDate())) {

            throw new InvalidRequestException(
                    "Leave cannot be applied before joining date."
            );
        }
    }

    private LeaveBalance requireLeaveBalance(
            Integer employeeId,
            Integer leaveTypeId,
            Integer balanceYear) {

        LeaveBalance leaveBalance = leaveBalanceRepository
                .findByEmployeeIdAndLeaveType_LeaveTypeIdAndBalanceYear(
                        employeeId,
                        leaveTypeId,
                        balanceYear
                )
                .orElseThrow(() ->
                        new ResourceConflictException(
                                "Leave balance has not been allocated "
                                        + "for the selected leave type "
                                        + "and year."
                        )
                );

        entityManager.refresh(
                leaveBalance,
                LockModeType.PESSIMISTIC_WRITE
        );

        return leaveBalance;
    }

    private void validateAvailableBalance(
            LeaveBalance leaveBalance,
            Integer requestedDays) {

        int remainingDays =
                leaveBalance.getAllocatedDays()
                        - leaveBalance.getUsedDays();

        if (requestedDays > remainingDays) {

            throw new ResourceConflictException(
                    "Insufficient leave balance. Available days: "
                            + remainingDays
            );
        }
    }

    private LeaveType requireLeaveTypeById(
            Integer leaveTypeId) {

        if (leaveTypeId == null || leaveTypeId <= 0) {

            throw new InvalidRequestException(
                    "A valid leave type ID is required."
            );
        }

        return leaveTypeRepository
                .findById(leaveTypeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Leave type was not found."
                        )
                );
    }

    private LeaveRequest requireLeaveRequestById(
            Integer leaveRequestId) {

        if (leaveRequestId == null
                || leaveRequestId <= 0) {

            throw new InvalidRequestException(
                    "A valid leave request ID is required."
            );
        }

        return leaveRequestRepository
                .findById(leaveRequestId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Leave application was not found."
                        )
                );
    }

    private Employee requireEmployeeById(
            Integer employeeId) {

        return employeeRepository
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee was not found."
                        )
                );
    }

    private Employee requireCurrentEmployee(
            boolean lock) {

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

        if (lock) {

            entityManager.refresh(
                    employee,
                    LockModeType.PESSIMISTIC_WRITE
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

    private String normalizeReason(
            String reason) {

        if (reason == null || reason.isBlank()) {

            throw new InvalidRequestException(
                    "Leave reason is required."
            );
        }

        String normalizedReason = reason.trim();

        if (normalizedReason.length()
                > MAX_REASON_LENGTH) {

            throw new InvalidRequestException(
                    "Leave reason cannot exceed 500 characters."
            );
        }

        return normalizedReason;
    }

    private String normalizeReviewRemarks(
            String reviewRemarks,
            LeaveStatus decision) {

        if (reviewRemarks == null
                || reviewRemarks.isBlank()) {

            if (decision == LeaveStatus.REJECTED) {

                throw new InvalidRequestException(
                        "Rejection reason is required."
                );
            }

            return null;
        }

        String normalizedRemarks =
                reviewRemarks.trim();

        if (normalizedRemarks.length()
                > MAX_REMARKS_LENGTH) {

            throw new InvalidRequestException(
                    "Review remarks cannot exceed 500 characters."
            );
        }

        return normalizedRemarks;
    }

    private LeaveRequestResponse toResponse(
            LeaveRequest leaveRequest) {

        return new LeaveRequestResponse(

                leaveRequest.getLeaveRequestId(),

                leaveRequest.getEmployeeId(),

                leaveRequest.getLeaveType().getLeaveTypeId(),

                leaveRequest.getLeaveType().getLeaveName(),

                leaveRequest.getLeaveType().getPaid(),

                leaveRequest.getStartDate(),

                leaveRequest.getEndDate(),

                leaveRequest.getTotalDays(),

                leaveRequest.getReason(),

                leaveRequest.getStatus(),

                leaveRequest.getReviewedBy(),

                leaveRequest.getReviewedAt(),

                leaveRequest.getReviewRemarks(),

                leaveRequest.getCreatedAt(),

                leaveRequest.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveRequestResponse> getMyLeaveRequestsPaginated(PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "LEAVE_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee(false);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "leaveRequestId"));

        return leaveRequestRepository
                .findByEmployeeIdOrderByStartDateDesc(
                        employee.getEmployeeId(), pageable
                )
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveRequestResponse> getPendingTeamLeaveRequestsPaginated(PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "LEAVE_REVIEW_TEAM"
        );

        Employee manager = requireCurrentEmployee(false);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.unsorted());

        return leaveRequestRepository
                .findTeamLeaveRequestsByStatus(
                        manager.getEmployeeId(),
                        LeaveStatus.PENDING, pageable
                )
                .map(this::toResponse);
    }
}
