package com.hrms.backend.shift.service;

import com.hrms.backend.shift.entity.Shift;

import java.time.LocalTime;
import java.util.List;

public interface ShiftService {

    Shift createShift(String shiftName, LocalTime startTime, LocalTime endTime, Integer graceMinutes);

    List<Shift> getAllShifts();

    Shift getShiftById(Integer shiftId);

    Shift updateShift(Integer shiftId, String shiftName, LocalTime startTime, LocalTime endTime, Integer graceMinutes);

    void deleteShift(Integer shiftId);
}
