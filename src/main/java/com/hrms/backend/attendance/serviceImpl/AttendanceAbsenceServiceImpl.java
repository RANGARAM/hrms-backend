package com.hrms.backend.attendance.serviceImpl;

import com.hrms.backend.attendance.entity.AttendanceRecord;
import com.hrms.backend.attendance.enums.AttendanceStatus;
import com.hrms.backend.attendance.repository.AttendanceRepository;
import com.hrms.backend.attendance.service.AttendanceAbsenceService;

import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.employee.repository.EmployeeRepository;

import com.hrms.backend.holiday.repository.HolidayRepository;

import com.hrms.backend.shift.entity.Shift;
import com.hrms.backend.shift.repository.ShiftRepository;

import com.hrms.backend.leave.enums.LeaveStatus;
import com.hrms.backend.leave.repository.LeaveRequestRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.beans.factory.annotation.Value;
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
public class AttendanceAbsenceServiceImpl
        implements AttendanceAbsenceService {

    private static final int CHECK_OUT_EXTENSION_HOURS = 6;

    private final AttendanceRepository attendanceRepository;

    private final LeaveRequestRepository leaveRequestRepository;

    private final EntityManager entityManager;

    private final HolidayRepository holidayRepository;

    private final EmployeeRepository employeeRepository;

    private final ShiftRepository shiftRepository;

    private final Set<DayOfWeek> workingDays;

    private final ZoneId attendanceZone;

    public AttendanceAbsenceServiceImpl(
            AttendanceRepository attendanceRepository,
            EntityManager entityManager,
            HolidayRepository holidayRepository,
            EmployeeRepository employeeRepository,
            ShiftRepository shiftRepository,
            @Value("${hrms.attendance.working-days}")
            String workingDays,
            @Value("${hrms.attendance.time-zone:Asia/Kolkata}")
            String timeZone,
            LeaveRequestRepository leaveRequestRepository) {

        this.attendanceRepository = attendanceRepository;
        this.entityManager = entityManager;
        this.holidayRepository = holidayRepository;
        this.employeeRepository = employeeRepository;
        this.shiftRepository = shiftRepository;

        this.attendanceZone = ZoneId.of(timeZone);

        this.workingDays = Arrays.stream(workingDays.split(","))
                .map(String::trim)
                .map(DayOfWeek::valueOf)
                .collect(Collectors.toUnmodifiableSet());
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getExpiredEmployeeIds(Instant now) {

        Instant cutoff = now.minus(
                CHECK_OUT_EXTENSION_HOURS,
                ChronoUnit.HOURS
        );

        return attendanceRepository
                .findEmployeeIdsWithExpiredPendingAttendance(
                        AttendanceStatus.PENDING,
                        cutoff
                );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int markExpiredPendingAttendance(
            Integer employeeId,
            Instant now) {

        Employee employee = entityManager.find(
                Employee.class,
                employeeId,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (employee == null) {
            return 0;
        }

        List<AttendanceRecord> records =
                attendanceRepository.findByEmployeeIdAndStatus(
                        employeeId,
                        AttendanceStatus.PENDING
                );

        int updatedCount = 0;

        for (AttendanceRecord attendance : records) {

            Instant deadline = attendance.getShiftEndAt()
                    .plus(
                            CHECK_OUT_EXTENSION_HOURS,
                            ChronoUnit.HOURS
                    );

            if (attendance.getCheckOut() != null) {
                continue;
            }

            if (now.isBefore(deadline)) {
                continue;
            }

            attendance.setStatus(AttendanceStatus.ABSENT);

            attendance.setUpdatedAt(
                    Instant.now().truncatedTo(ChronoUnit.SECONDS)
            );

            attendanceRepository.save(attendance);

            updatedCount++;
        }

        return updatedCount;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getActiveEmployeeIds() {

        return employeeRepository
                .findByStatusOrderByEmployeeCodeAsc(
                        EmployeeStatus.ACTIVE
                )
                .stream()
                .map(Employee::getEmployeeId)
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int markAbsentForNoCheckIn(
            Integer employeeId,
            Instant now) {

        Employee employee = entityManager.find(
                Employee.class,
                employeeId,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (employee == null ||
                employee.getStatus() != EmployeeStatus.ACTIVE) {
            return 0;
        }

        if (employee.getShiftId() == null) {
            return 0;
        }

        Shift shift = shiftRepository
                .findById(employee.getShiftId())
                .orElseThrow(() -> new IllegalStateException(
                        "Assigned shift was not found."
                ));

        LocalDate attendanceDate =
                now.atZone(attendanceZone)
                        .toLocalDate()
                        .minusDays(1);

        Instant shiftEndAt =
                calculateShiftEndAt(shift, attendanceDate);

        // Handle overnight shifts that have not yet ended.
        if (now.isBefore(shiftEndAt)) {

            attendanceDate = attendanceDate.minusDays(1);

            shiftEndAt = calculateShiftEndAt(
                    shift,
                    attendanceDate
            );
        }

        if (attendanceDate.isBefore(employee.getJoiningDate())) {
            return 0;
        }

        if (!isCompanyWorkingDay(attendanceDate)) {
            return 0;
        }

        Instant shiftStartAt = attendanceDate
                .atTime(shift.getStartTime())
                .atZone(attendanceZone)
                .toInstant();

        if (!shiftEndAt.isAfter(shiftStartAt)) {
            throw new IllegalStateException(
                    "Invalid assigned shift timings."
            );
        }

        if (now.isBefore(shiftEndAt)) {
            return 0;
        }

        if (attendanceRepository
                .findByEmployeeIdAndAttendanceDate(
                        employeeId,
                        attendanceDate
                )
                .isPresent()) {

            return 0;
        }

        AttendanceRecord attendance = new AttendanceRecord();

        attendance.setEmployeeId(employeeId);
        attendance.setShift(shift);

        attendance.setShiftName(shift.getShiftName());
        attendance.setAttendanceDate(attendanceDate);
        attendance.setShiftStartAt(shiftStartAt);
        attendance.setShiftEndAt(shiftEndAt);
        attendance.setGraceMinutes(shift.getGraceMinutes());

        attendance.setCheckIn(null);
        attendance.setCheckOut(null);

        boolean approvedLeave = leaveRequestRepository
                .existsByEmployeeIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employeeId,
                        LeaveStatus.APPROVED,
                        attendanceDate,
                        attendanceDate
                );

        attendance.setStatus(
                approvedLeave
                        ? AttendanceStatus.ON_LEAVE
                        : AttendanceStatus.ABSENT
        );

        attendance.setWorkedMinutes(0);
        attendance.setLateMinutes(0);
        attendance.setEarlyDepartureMinutes(0);
        attendance.setOvertimeMinutes(0);

        Instant updatedAt =
                Instant.now().truncatedTo(ChronoUnit.SECONDS);

        attendance.setCreatedAt(updatedAt);
        attendance.setUpdatedAt(updatedAt);

        attendanceRepository.save(attendance);

        return 1;
    }

    private boolean isCompanyWorkingDay(
            LocalDate attendanceDate) {

        if (!workingDays.contains(
                attendanceDate.getDayOfWeek())) {

            return false;
        }

        return !holidayRepository.existsByHolidayDate(
                attendanceDate
        );
    }

    private Instant calculateShiftEndAt(
            Shift shift,
            LocalDate attendanceDate) {

        boolean overnightShift =
                shift.getEndTime().isBefore(
                        shift.getStartTime()
                );

        LocalDate shiftEndDate = overnightShift
                ? attendanceDate.plusDays(1)
                : attendanceDate;

        return shiftEndDate
                .atTime(shift.getEndTime())
                .atZone(attendanceZone)
                .toInstant();
    }
}