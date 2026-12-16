package com.hrms.backend.timesheet.serviceImpl;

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

import com.hrms.backend.identity.entity.User;
import com.hrms.backend.identity.service.AuthorizationService;
import com.hrms.backend.identity.service.UserManagementService;

import com.hrms.backend.timesheet.dto.TimesheetSubmitRequest;
import com.hrms.backend.timesheet.dto.TimesheetResponse;
import com.hrms.backend.timesheet.entity.Timesheet;
import com.hrms.backend.timesheet.enums.TimesheetStatus;
import com.hrms.backend.timesheet.repository.TimesheetRepository;
import com.hrms.backend.timesheet.service.TimesheetService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class TimesheetServiceImpl implements TimesheetService {

    private static final int MAX_DESCRIPTION_LENGTH = 500;

    private static final int MAX_REMARKS_LENGTH = 500;

    private final TimesheetRepository timesheetRepository;

    private final AttendanceRepository attendanceRepository;

    private final EmployeeRepository employeeRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final EntityManager entityManager;

    private final ZoneId attendanceZone;

    public TimesheetServiceImpl(
            TimesheetRepository timesheetRepository,
            AttendanceRepository attendanceRepository,
            EmployeeRepository employeeRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,
            EntityManager entityManager,
            @Value("${hrms.attendance.time-zone:Asia/Kolkata}")
            String timeZone) {

        this.timesheetRepository = timesheetRepository;
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
        this.authorizationService = authorizationService;
        this.userManagementService = userManagementService;
        this.entityManager = entityManager;
        this.attendanceZone = ZoneId.of(timeZone);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TimesheetResponse submitTimesheet(
            TimesheetSubmitRequest request) {

        authorizationService.requirePermission(
                "TIMESHEET_SUBMIT"
        );

        Employee employee = requireCurrentEmployee(true);

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        if (request == null) {
            throw new InvalidRequestException(
                    "Timesheet request is required."
            );
        }

        LocalDate workDate = request.workDate();

        validateWorkDate(workDate, employee, now);

        String workDescription =
                normalizeWorkDescription(
                        request.workDescription()
                );

        AttendanceRecord attendance =
                attendanceRepository
                        .findByEmployeeIdAndAttendanceDate(
                                employee.getEmployeeId(),
                                workDate
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Attendance was not found " +
                                                "for the selected work date."
                                )
                        );

        validateCompletedAttendance(attendance);

        validateReportedMinutes(
                request.workedMinutes(),
                request.overtimeMinutes(),
                attendance
        );

        Timesheet timesheet = timesheetRepository
                .findByAttendance_AttendanceId(
                        attendance.getAttendanceId()
                )
                .orElse(null);

        if (timesheet == null) {

            timesheet = new Timesheet();

            timesheet.setAttendance(attendance);
            timesheet.setCreatedAt(now);

        } else {

            if (timesheet.getStatus()
                    != TimesheetStatus.REJECTED) {

                throw new ResourceConflictException(
                        "A pending or approved timesheet " +
                                "already exists for this work date."
                );
            }
        }

        timesheet.setWorkDescription(workDescription);

        timesheet.setWorkedMinutes(
                request.workedMinutes()
        );

        timesheet.setOvertimeMinutes(
                request.overtimeMinutes()
        );

        timesheet.setStatus(TimesheetStatus.PENDING);

        timesheet.setReviewedBy(null);
        timesheet.setReviewedAt(null);
        timesheet.setReviewRemarks(null);

        timesheet.setUpdatedAt(now);

        return toResponse(
                timesheetRepository.save(timesheet)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimesheetResponse> getMyTimesheets() {

        authorizationService.requirePermission(
                "TIMESHEET_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee(false);

        return timesheetRepository
                .findByAttendance_EmployeeIdOrderByAttendance_AttendanceDateDesc(
                        employee.getEmployeeId()
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimesheetResponse> getPendingTeamTimesheets() {

        authorizationService.requirePermission(
                "TIMESHEET_REVIEW_TEAM"
        );

        Employee manager = requireCurrentEmployee(false);

        return timesheetRepository
                .findTeamTimesheetsByStatus(
                        manager.getEmployeeId(),
                        TimesheetStatus.PENDING
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TimesheetResponse approveTimesheet(
            Integer timesheetId,
            String reviewRemarks) {

        return reviewTimesheet(
                timesheetId,
                reviewRemarks,
                TimesheetStatus.APPROVED
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TimesheetResponse rejectTimesheet(
            Integer timesheetId,
            String reviewRemarks) {

        return reviewTimesheet(
                timesheetId,
                reviewRemarks,
                TimesheetStatus.REJECTED
        );
    }

    private TimesheetResponse reviewTimesheet(
            Integer timesheetId,
            String reviewRemarks,
            TimesheetStatus decision) {

        authorizationService.requirePermission(
                "TIMESHEET_REVIEW_TEAM"
        );

        Employee manager = requireCurrentEmployee(false);

        if (timesheetId == null || timesheetId <= 0) {

            throw new InvalidRequestException(
                    "A valid timesheet ID is required."
            );
        }

        Timesheet timesheet = timesheetRepository
                .findById(timesheetId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Timesheet was not found."
                        )
                );

        Integer employeeId = timesheet
                .getAttendance()
                .getEmployeeId();

        Employee employee = employeeRepository
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee was not found."
                        )
                );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (manager.getEmployeeId().equals(employeeId)
                || !manager.getEmployeeId()
                .equals(employee.getManagerId())) {

            throw new AccessDeniedException(
                    "You can review timesheets only " +
                            "for your direct reporting employees."
            );
        }

        // Reload the latest timesheet after acquiring
        // the employee-level lock.

        entityManager.refresh(
                timesheet,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (timesheet.getStatus()
                != TimesheetStatus.PENDING) {

            throw new ResourceConflictException(
                    "Only pending timesheets can be reviewed."
            );
        }

        String normalizedRemarks =
                normalizeReviewRemarks(
                        reviewRemarks,
                        decision
                );

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        timesheet.setStatus(decision);

        timesheet.setReviewedBy(
                manager.getEmployeeId()
        );

        timesheet.setReviewedAt(now);

        timesheet.setReviewRemarks(normalizedRemarks);

        timesheet.setUpdatedAt(now);

        return toResponse(
                timesheetRepository.save(timesheet)
        );
    }

    private Employee requireCurrentEmployee(boolean lock) {

        Integer userId =
                authorizationService.getCurrentUserId();

        User user = userManagementService
                .getUserById(userId);

        Employee employee = user.getEmployee();

        if (employee == null) {

            throw new AccessDeniedException(
                    "No employee profile is associated " +
                            "with this user."
            );
        }

        if (lock) {

            entityManager.refresh(
                    employee,
                    LockModeType.PESSIMISTIC_WRITE
            );
        }

        if (employee.getStatus() != EmployeeStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Employee profile is not active."
            );
        }

        return employee;
    }

    private void validateWorkDate(
            LocalDate workDate,
            Employee employee,
            Instant now) {

        if (workDate == null) {

            throw new InvalidRequestException(
                    "Work date is required."
            );
        }

        LocalDate currentDate = now
                .atZone(attendanceZone)
                .toLocalDate();

        if (workDate.isAfter(currentDate)) {

            throw new InvalidRequestException(
                    "Timesheet cannot be submitted " +
                            "for a future date."
            );
        }

        if (workDate.isBefore(employee.getJoiningDate())) {

            throw new InvalidRequestException(
                    "Work date cannot be before " +
                            "the employee joining date."
            );
        }
    }

    private void validateCompletedAttendance(
            AttendanceRecord attendance) {

        if (attendance.getStatus() == AttendanceStatus.PENDING
                || attendance.getCheckIn() == null
                || attendance.getCheckOut() == null) {

            throw new InvalidRequestException(
                    "Complete check-in and check-out " +
                            "before submitting a timesheet."
            );
        }

        if (attendance.getStatus() == AttendanceStatus.ON_LEAVE) {

            throw new InvalidRequestException(
                    "Timesheet cannot be submitted " +
                            "for approved leave attendance."
            );
        }

        if (attendance.getWorkedMinutes() == null
                || attendance.getWorkedMinutes() <= 0) {

            throw new InvalidRequestException(
                    "Attendance does not contain " +
                            "valid worked minutes."
            );
        }
    }

    private void validateReportedMinutes(
            Integer workedMinutes,
            Integer overtimeMinutes,
            AttendanceRecord attendance) {

        if (workedMinutes == null || workedMinutes <= 0) {

            throw new InvalidRequestException(
                    "Worked minutes must be greater than zero."
            );
        }

        if (overtimeMinutes == null || overtimeMinutes < 0) {

            throw new InvalidRequestException(
                    "Overtime minutes cannot be negative."
            );
        }

        if (workedMinutes > attendance.getWorkedMinutes()) {

            throw new InvalidRequestException(
                    "Reported worked minutes cannot exceed " +
                            "attendance worked minutes."
            );
        }

        Integer attendanceOvertime =
                attendance.getOvertimeMinutes();

        if (attendanceOvertime == null) {
            attendanceOvertime = 0;
        }

        if (overtimeMinutes > attendanceOvertime) {

            throw new InvalidRequestException(
                    "Requested overtime cannot exceed " +
                            "attendance overtime."
            );
        }

        if (overtimeMinutes > workedMinutes) {

            throw new InvalidRequestException(
                    "Overtime minutes cannot exceed " +
                            "reported worked minutes."
            );
        }
    }

    private String normalizeWorkDescription(
            String workDescription) {

        if (workDescription == null
                || workDescription.isBlank()) {

            throw new InvalidRequestException(
                    "Work description is required."
            );
        }

        String normalized = workDescription.trim();

        if (normalized.length() > MAX_DESCRIPTION_LENGTH) {

            throw new InvalidRequestException(
                    "Work description cannot exceed " +
                            "500 characters."
            );
        }

        return normalized;
    }

    private String normalizeReviewRemarks(
            String reviewRemarks,
            TimesheetStatus decision) {

        if (reviewRemarks == null
                || reviewRemarks.isBlank()) {

            if (decision == TimesheetStatus.REJECTED) {

                throw new InvalidRequestException(
                        "Rejection reason is required."
                );
            }

            return null;
        }

        String normalized = reviewRemarks.trim();

        if (normalized.length() > MAX_REMARKS_LENGTH) {

            throw new InvalidRequestException(
                    "Review remarks cannot exceed " +
                            "500 characters."
            );
        }

        return normalized;
    }

    private TimesheetResponse toResponse(
            Timesheet timesheet) {

        AttendanceRecord attendance =
                timesheet.getAttendance();

        return new TimesheetResponse(

                timesheet.getTimesheetId(),

                attendance.getAttendanceId(),

                attendance.getEmployeeId(),

                attendance.getAttendanceDate(),

                timesheet.getWorkDescription(),

                attendance.getWorkedMinutes(),

                attendance.getOvertimeMinutes(),

                timesheet.getWorkedMinutes(),

                timesheet.getOvertimeMinutes(),

                timesheet.getStatus(),

                timesheet.getReviewedBy(),

                timesheet.getReviewedAt(),

                timesheet.getReviewRemarks(),

                timesheet.getCreatedAt(),

                timesheet.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TimesheetResponse> getMyTimesheetsPaginated(PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "TIMESHEET_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee(false);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "timesheetId"));

        return timesheetRepository
                .findByAttendance_EmployeeIdOrderByAttendance_AttendanceDateDesc(
                        employee.getEmployeeId(), pageable
                )
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TimesheetResponse> getPendingTeamTimesheetsPaginated(PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "TIMESHEET_REVIEW_TEAM"
        );

        Employee manager = requireCurrentEmployee(false);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.unsorted());

        return timesheetRepository
                .findTeamTimesheetsByStatus(
                        manager.getEmployeeId(),
                        TimesheetStatus.PENDING, pageable
                )
                .map(this::toResponse);
    }
}
