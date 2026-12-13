package com.hrms.backend.shift.serviceImpl;

import com.hrms.backend.attendance.repository.AttendanceRepository;
import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;
import com.hrms.backend.employee.repository.EmployeeRepository;
import com.hrms.backend.identity.service.AuthorizationService;
import com.hrms.backend.shift.entity.Shift;
import com.hrms.backend.shift.repository.ShiftRepository;
import com.hrms.backend.shift.service.ShiftService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

@Service
public class ShiftServiceImpl implements ShiftService {

    private static final int SHIFT_NAME_MAX_LENGTH = 100;

    private final AttendanceRepository attendanceRepository;

    private final ShiftRepository shiftRepository;

    private final EmployeeRepository employeeRepository;

    private final AuthorizationService authorizationService;

    private static final int MAX_GRACE_MINUTES = 30;

    public ShiftServiceImpl(
            ShiftRepository shiftRepository,
            EmployeeRepository employeeRepository,
            AuthorizationService authorizationService,
            AttendanceRepository attendanceRepository) {

        this.shiftRepository = shiftRepository;
        this.employeeRepository = employeeRepository;
        this.authorizationService = authorizationService;
        this.attendanceRepository = attendanceRepository;
    }

    @Override
    @Transactional
    public Shift createShift(String shiftName, LocalTime startTime, LocalTime endTime, Integer graceMinutes) {
        authorizationService.requirePermission("SHIFT_CREATE");
        String normalizedName = normalizeShiftName(shiftName);
        validateShiftTimings(startTime, endTime, graceMinutes);

        if (shiftRepository.existsByShiftName(normalizedName)) {
            throw new ResourceConflictException(
                    "A shift with this name already exists."
            );
        }

        Instant now = Instant.now();

        Shift shift = new Shift();

        shift.setShiftName(normalizedName);
        shift.setStartTime(startTime);
        shift.setEndTime(endTime);
        shift.setGraceMinutes(graceMinutes);
        shift.setCreatedAt(now);
        shift.setUpdatedAt(now);

        return shiftRepository.save(shift);
    }

    private void validateShiftTimings(
            LocalTime startTime,
            LocalTime endTime,
            Integer graceMinutes) {

        if (startTime == null || endTime == null) {
            throw new InvalidRequestException(
                    "Shift start time and end time are required."
            );
        }

        if (startTime.getNano() != 0 || endTime.getNano() != 0) {
            throw new InvalidRequestException(
                    "Shift timings must use whole-second precision."
            );
        }

        if (startTime.equals(endTime)) {
            throw new InvalidRequestException(
                    "Shift start time and end time cannot be the same."
            );
        }

        if (graceMinutes == null
                || graceMinutes < 0
                || graceMinutes > MAX_GRACE_MINUTES) {

            throw new InvalidRequestException(
                    "Grace minutes must be between 0 and "
                            + MAX_GRACE_MINUTES + "."
            );
        }

        Duration shiftDuration = Duration.between(startTime, endTime);

        // Handle overnight shifts
        if (endTime.isBefore(startTime)) {
            shiftDuration = shiftDuration.plusDays(1);
        }

        if (Duration.ofMinutes(graceMinutes).compareTo(shiftDuration) >= 0) {
            throw new InvalidRequestException(
                    "Grace minutes must be shorter than the shift duration."
            );
        }
    }

    private String normalizeShiftName(String shiftName) {

        if (!StringUtils.hasText(shiftName)) {
            throw new InvalidRequestException(
                    "Shift name is required."
            );
        }

        String normalizedName = shiftName.trim();

        if (normalizedName.length() > SHIFT_NAME_MAX_LENGTH) {

            throw new InvalidRequestException(
                    "Shift name must be at most 100 characters."
            );
        }

        return normalizedName;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Shift> getAllShifts() {
        authorizationService.requirePermission("SHIFT_VIEW");
        return shiftRepository.findAllByOrderByShiftNameAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public Shift getShiftById(Integer shiftId) {
        authorizationService.requirePermission("SHIFT_VIEW");
        return requireShift(shiftId);
    }

    @Override
    @Transactional
    public Shift updateShift(Integer shiftId, String shiftName, LocalTime startTime, LocalTime endTime, Integer graceMinutes) {
        authorizationService.requirePermission("SHIFT_UPDATE");
        Shift shift = requireShift(shiftId);
        String normalizedName = normalizeShiftName(shiftName);
        validateShiftTimings(startTime, endTime, graceMinutes);

        if (shiftRepository.existsByShiftNameAndShiftIdNot(normalizedName, shiftId)) {
            throw new ResourceConflictException(
                    "A shift with this name already exists."
            );
        }
        shift.setShiftName(normalizedName);
        shift.setStartTime(startTime);
        shift.setEndTime(endTime);
        shift.setGraceMinutes(graceMinutes);
        shift.setUpdatedAt(Instant.now());

        return shiftRepository.save(shift);
    }

    @Override
    @Transactional
    public void deleteShift(Integer shiftId) {
        authorizationService.requirePermission("SHIFT_DELETE");
        Shift shift = requireShift(shiftId);
        if (employeeRepository.existsByShiftId(shiftId)) {
            throw new ResourceConflictException(
                    "Shift cannot be deleted because it is "
                    + "currently assigned to one or more employees."
            );
        }
        if (attendanceRepository.existsByShift_ShiftId(shiftId)) {
            throw new ResourceConflictException(
                    "Cannot delete a shift referenced by attendance records."
            );
        }
        shiftRepository.delete(shift);
    }

    private Shift requireShift(Integer shiftId) {
        if (shiftId == null || shiftId <= 0) {
            throw new InvalidRequestException("A valid shift ID is required.");
        }
        return shiftRepository.findById(shiftId).orElseThrow(() -> new ResourceNotFoundException("Shift was not found."));
    }
}
