package com.hrms.backend.attendance.serviceImpl;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.util.PaginationUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.hrms.backend.attendance.dto.AttendanceResponse;
import com.hrms.backend.attendance.entity.AttendanceRecord;
import com.hrms.backend.attendance.enums.AttendanceStatus;
import com.hrms.backend.attendance.repository.AttendanceRepository;
import com.hrms.backend.attendance.service.AttendanceService;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;

import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.employee.repository.EmployeeRepository;

import com.hrms.backend.holiday.repository.HolidayRepository;

import com.hrms.backend.identity.entity.User;
import com.hrms.backend.identity.service.AuthorizationService;
import com.hrms.backend.identity.service.UserManagementService;

import com.hrms.backend.leave.enums.LeaveStatus;
import com.hrms.backend.leave.repository.LeaveRequestRepository;

import com.hrms.backend.shift.entity.Shift;
import com.hrms.backend.shift.repository.ShiftRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.temporal.ChronoUnit;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private static final int CHECK_OUT_EXTENSION_HOURS = 6;

    private static final int FULL_DAY_PERCENTAGE = 90;

    private static final int HALF_DAY_PERCENTAGE = 50;

    private final AttendanceRepository attendanceRepository;

    private final EmployeeRepository employeeRepository;

    private final ShiftRepository shiftRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final EntityManager entityManager;

    private final LeaveRequestRepository leaveRequestRepository;

    private final HolidayRepository holidayRepository;

    private final ZoneId attendanceZone;

    private final Set<DayOfWeek> workingDays;

    public AttendanceServiceImpl(
            AttendanceRepository attendanceRepository,
            EmployeeRepository employeeRepository,
            ShiftRepository shiftRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,
            EntityManager entityManager,
            LeaveRequestRepository leaveRequestRepository,
            HolidayRepository holidayRepository,

            @Value("${hrms.attendance.time-zone:Asia/Kolkata}")
            String timeZone,

            @Value("${hrms.attendance.working-days}")
            String configuredWorkingDays) {

        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
        this.shiftRepository = shiftRepository;
        this.authorizationService = authorizationService;
        this.userManagementService = userManagementService;
        this.entityManager = entityManager;
        this.leaveRequestRepository = leaveRequestRepository;
        this.holidayRepository = holidayRepository;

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
    public AttendanceResponse checkIn() {

        authorizationService.requirePermission(
                "ATTENDANCE_MARK"
        );

        Employee employee = requireCurrentEmployee(true);

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        Integer employeeId = employee.getEmployeeId();

        if (employee.getShiftId() == null) {

            throw new InvalidRequestException(
                    "No shift is assigned to the employee."
            );
        }

        Shift shift = shiftRepository
                .findById(employee.getShiftId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Assigned shift was not found."
                        )
                );

        resolvePendingAttendance(employeeId, now);

        LocalDate attendanceDate =
                resolveAttendanceDate(shift, now);

        if (attendanceDate.isBefore(
                employee.getJoiningDate())) {

            throw new InvalidRequestException(
                    "Attendance cannot be marked before the joining date."
            );
        }

        // Prevent check-in on approved leave working dates.

        validateApprovedLeave(
                employeeId,
                attendanceDate
        );

        if (attendanceRepository
                .findByEmployeeIdAndAttendanceDate(
                        employeeId,
                        attendanceDate
                ).isPresent()) {

            throw new ResourceConflictException(
                    "Attendance has already been recorded "
                            + "for this working date."
            );
        }

        Instant shiftStartAt = attendanceDate
                .atTime(shift.getStartTime())
                .atZone(attendanceZone)
                .toInstant();

        LocalDate shiftEndDate = isOvernightShift(shift)
                ? attendanceDate.plusDays(1)
                : attendanceDate;

        Instant shiftEndAt = shiftEndDate
                .atTime(shift.getEndTime())
                .atZone(attendanceZone)
                .toInstant();

        if (!shiftEndAt.isAfter(shiftStartAt)) {

            throw new InvalidRequestException(
                    "Invalid assigned shift timings."
            );
        }

        if (!now.isBefore(shiftEndAt)) {

            throw new InvalidRequestException(
                    "The scheduled shift has already ended."
            );
        }

        AttendanceRecord attendance =
                new AttendanceRecord();

        attendance.setEmployeeId(employeeId);

        attendance.setShift(shift);

        attendance.setShiftName(
                shift.getShiftName()
        );

        attendance.setShiftStartAt(shiftStartAt);

        attendance.setShiftEndAt(shiftEndAt);

        attendance.setGraceMinutes(
                shift.getGraceMinutes()
        );

        attendance.setAttendanceDate(attendanceDate);

        attendance.setCheckIn(now);

        attendance.setStatus(
                AttendanceStatus.PENDING
        );

        attendance.setCreatedAt(now);

        attendance.setUpdatedAt(now);

        return toResponse(
                attendanceRepository.save(attendance)
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AttendanceResponse checkOut() {

        authorizationService.requirePermission(
                "ATTENDANCE_MARK"
        );

        Employee employee = requireCurrentEmployee(true);

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        AttendanceRecord attendance =
                requirePendingAttendance(
                        employee.getEmployeeId()
                );

        Instant deadline =
                calculateCheckOutDeadline(attendance);

        if (!now.isBefore(deadline)) {

            throw new InvalidRequestException(
                    "The check-out deadline has expired."
            );
        }

        if (attendance.getCheckIn() == null
                || attendance.getCheckOut() != null) {

            throw new ResourceConflictException(
                    "Invalid pending attendance record."
            );
        }

        if (!now.isAfter(attendance.getCheckIn())) {

            throw new InvalidRequestException(
                    "Check-out must be after check-in."
            );
        }

        attendance.setCheckOut(now);

        calculateAttendance(attendance);

        attendance.setUpdatedAt(now);

        return toResponse(
                attendanceRepository.save(attendance)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getMyAttendance(
            LocalDate from,
            LocalDate to) {

        authorizationService.requirePermission(
                "ATTENDANCE_VIEW_SELF"
        );

        Employee employee =
                requireCurrentEmployee(false);

        return getAttendanceRecords(
                employee.getEmployeeId(),
                from,
                to
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getEmployeeAttendance(
            Integer employeeId,
            LocalDate from,
            LocalDate to) {

        boolean canViewAll =
                authorizationService.hasPermission(
                        "ATTENDANCE_VIEW_ALL"
                );

        boolean canViewTeam =
                authorizationService.hasPermission(
                        "ATTENDANCE_VIEW_TEAM"
                );

        if (!canViewAll && !canViewTeam) {

            throw new AccessDeniedException(
                    "You do not have permission "
                            + "to view employee attendance."
            );
        }

        if (employeeId == null || employeeId <= 0) {

            throw new InvalidRequestException(
                    "A valid employee ID is required."
            );
        }

        Employee employee = employeeRepository
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee was not found."
                        )
                );

        if (!canViewAll) {

            Employee currentEmployee =
                    requireCurrentEmployee(false);

            if (!currentEmployee.getEmployeeId()
                    .equals(employee.getManagerId())) {

                throw new AccessDeniedException(
                        "The selected employee "
                                + "does not belong to your team."
                );
            }
        }

        return getAttendanceRecords(
                employeeId,
                from,
                to
        );
    }

    private void validateApprovedLeave(
            Integer employeeId,
            LocalDate attendanceDate) {

        if (!workingDays.contains(
                attendanceDate.getDayOfWeek())) {

            return;
        }

        if (holidayRepository.existsByHolidayDate(
                attendanceDate)) {

            return;
        }

        boolean approvedLeave = leaveRequestRepository
                .existsByEmployeeIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employeeId,
                        LeaveStatus.APPROVED,
                        attendanceDate,
                        attendanceDate
                );

        if (approvedLeave) {

            throw new ResourceConflictException(
                    "Check-in is not allowed "
                            + "on an approved leave date."
            );
        }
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

    private Instant calculateCheckOutDeadline(
            AttendanceRecord attendance) {

        return attendance.getShiftEndAt()
                .plus(
                        CHECK_OUT_EXTENSION_HOURS,
                        ChronoUnit.HOURS
                );
    }

    private void resolvePendingAttendance(
            Integer employeeId,
            Instant now) {

        List<AttendanceRecord> records =
                attendanceRepository
                        .findByEmployeeIdAndStatus(
                                employeeId,
                                AttendanceStatus.PENDING
                        );

        if (records.size() > 1) {

            throw new ResourceConflictException(
                    "Multiple pending attendance records were found."
            );
        }

        for (AttendanceRecord attendance : records) {

            Instant deadline =
                    calculateCheckOutDeadline(attendance);

            if (now.isBefore(deadline)) {

                throw new ResourceConflictException(
                        "Please complete your pending attendance."
                );
            }

            attendance.setStatus(
                    AttendanceStatus.ABSENT
            );

            attendance.setUpdatedAt(now);

            attendanceRepository.save(attendance);
        }
    }

    private LocalDate resolveAttendanceDate(
            Shift shift,
            Instant now) {

        ZonedDateTime localDateTime =
                now.atZone(attendanceZone);

        LocalDate currentDate =
                localDateTime.toLocalDate();

        LocalTime currentTime =
                localDateTime.toLocalTime();

        if (isOvernightShift(shift)
                && currentTime.isBefore(
                shift.getEndTime())) {

            return currentDate.minusDays(1);
        }

        return currentDate;
    }

    private boolean isOvernightShift(Shift shift) {

        return shift.getEndTime()
                .isBefore(shift.getStartTime());
    }

    private AttendanceRecord requirePendingAttendance(
            Integer employeeId) {

        List<AttendanceRecord> records =
                attendanceRepository
                        .findByEmployeeIdAndStatus(
                                employeeId,
                                AttendanceStatus.PENDING
                        );

        if (records.isEmpty()) {

            throw new InvalidRequestException(
                    "No pending attendance was found."
            );
        }

        if (records.size() > 1) {

            throw new ResourceConflictException(
                    "Multiple pending attendance records were found."
            );
        }

        return records.get(0);
    }

    private void calculateAttendance(
            AttendanceRecord attendance) {

        Instant checkIn = attendance.getCheckIn();

        Instant checkOut = attendance.getCheckOut();

        Instant shiftStartAt =
                attendance.getShiftStartAt();

        Instant shiftEndAt =
                attendance.getShiftEndAt();

        long scheduledSeconds = Duration.between(
                shiftStartAt,
                shiftEndAt
        ).getSeconds();

        if (scheduledSeconds <= 0) {

            throw new ResourceConflictException(
                    "Invalid historical shift duration."
            );
        }

        long workedSeconds = Duration.between(
                checkIn,
                checkOut
        ).getSeconds();

        Instant graceDeadline = shiftStartAt.plus(
                attendance.getGraceMinutes(),
                ChronoUnit.MINUTES
        );

        boolean isLate =
                checkIn.isAfter(graceDeadline);

        long lateMinutes = isLate
                ? Duration.between(
                shiftStartAt,
                checkIn
        ).toMinutes()
                : 0;

        long earlyDepartureMinutes = Math.max(
                0,
                Duration.between(
                        checkOut,
                        shiftEndAt
                ).toMinutes()
        );

        long overtimeMinutes = Math.max(
                0,
                Duration.between(
                        shiftEndAt,
                        checkOut
                ).toMinutes()
        );

        attendance.setWorkedMinutes(
                Math.toIntExact(workedSeconds / 60)
        );

        attendance.setLateMinutes(
                Math.toIntExact(lateMinutes)
        );

        attendance.setEarlyDepartureMinutes(
                Math.toIntExact(earlyDepartureMinutes)
        );

        attendance.setOvertimeMinutes(
                Math.toIntExact(overtimeMinutes)
        );

        if (workedSeconds * 100
                >= scheduledSeconds * FULL_DAY_PERCENTAGE) {

            attendance.setStatus(
                    isLate
                            ? AttendanceStatus.LATE
                            : AttendanceStatus.PRESENT
            );

        } else if (workedSeconds * 100
                >= scheduledSeconds * HALF_DAY_PERCENTAGE) {

            attendance.setStatus(
                    AttendanceStatus.HALF_DAY
            );

        } else {

            attendance.setStatus(
                    AttendanceStatus.ABSENT
            );
        }
    }

    private List<AttendanceResponse> getAttendanceRecords(
            Integer employeeId,
            LocalDate from,
            LocalDate to) {

        validateDateRange(from, to);

        List<AttendanceRecord> records;

        if (from == null) {

            records = attendanceRepository
                    .findByEmployeeIdOrderByAttendanceDateDesc(
                            employeeId
                    );

        } else {

            records = attendanceRepository
                    .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                            employeeId,
                            from,
                            to
                    );
        }

        return records.stream()
                .map(this::toResponse)
                .toList();
    }

    private void validateDateRange(
            LocalDate from,
            LocalDate to) {

        if ((from == null) != (to == null)) {

            throw new InvalidRequestException(
                    "Both from and to dates must be provided."
            );
        }

        if (from != null && from.isAfter(to)) {

            throw new InvalidRequestException(
                    "From date cannot be after to date."
            );
        }
    }

    private AttendanceResponse toResponse(
            AttendanceRecord attendance) {

        return new AttendanceResponse(

                attendance.getAttendanceId(),

                attendance.getEmployeeId(),

                attendance.getShift().getShiftId(),

                attendance.getShiftName(),

                attendance.getAttendanceDate(),

                attendance.getShiftStartAt(),

                attendance.getShiftEndAt(),

                attendance.getGraceMinutes(),

                attendance.getCheckIn(),

                attendance.getCheckOut(),

                calculateCheckOutDeadline(attendance),

                attendance.getStatus(),

                attendance.getLateMinutes(),

                attendance.getEarlyDepartureMinutes(),

                attendance.getWorkedMinutes(),

                attendance.getOvertimeMinutes(),

                attendance.getCreatedAt(),

                attendance.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AttendanceResponse> getMyAttendancePaginated(
            LocalDate from,
            LocalDate to, PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "ATTENDANCE_VIEW_SELF"
        );

        Employee employee =
                requireCurrentEmployee(false);

        return getAttendanceRecordsPaginated(
                employee.getEmployeeId(),
                from,
                to, paginationRequest
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AttendanceResponse> getEmployeeAttendancePaginated(
            Integer employeeId,
            LocalDate from,
            LocalDate to, PaginationRequestDto paginationRequest) {

        boolean canViewAll =
                authorizationService.hasPermission(
                        "ATTENDANCE_VIEW_ALL"
                );

        boolean canViewTeam =
                authorizationService.hasPermission(
                        "ATTENDANCE_VIEW_TEAM"
                );

        if (!canViewAll && !canViewTeam) {

            throw new AccessDeniedException(
                    "You do not have permission "
                            + "to view employee attendance."
            );
        }

        if (employeeId == null || employeeId <= 0) {

            throw new InvalidRequestException(
                    "A valid employee ID is required."
            );
        }

        Employee employee = employeeRepository
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee was not found."
                        )
                );

        if (!canViewAll) {

            Employee currentEmployee =
                    requireCurrentEmployee(false);

            if (!currentEmployee.getEmployeeId()
                    .equals(employee.getManagerId())) {

                throw new AccessDeniedException(
                        "The selected employee "
                                + "does not belong to your team."
                );
            }
        }

        return getAttendanceRecordsPaginated(
                employeeId,
                from,
                to, paginationRequest
        );
    }

    private Page<AttendanceResponse> getAttendanceRecordsPaginated(
            Integer employeeId,
            LocalDate from,
            LocalDate to, PaginationRequestDto paginationRequest) {

        validateDateRange(from, to);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest,
                Sort.by(Sort.Direction.ASC, "attendanceId"));
        Page<AttendanceRecord> records;

        if (from == null) {

            records = attendanceRepository
                    .findByEmployeeIdOrderByAttendanceDateDesc(
                            employeeId, pageable
                    );

        } else {

            records = attendanceRepository
                    .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                            employeeId,
                            from,
                            to, pageable
                    );
        }

        return records
                .map(this::toResponse);
    }
}
