package com.hrms.backend.holiday.service;

import java.time.LocalDate;
import java.util.List;

import com.hrms.backend.holiday.entity.Holiday;

public interface HolidayService {

    Holiday createHoliday(
            String holidayName,
            LocalDate holidayDate,
            String description
    );

    List<Holiday> getAllHolidays(Integer year);

    Holiday getHolidayById(Integer holidayId);

    Holiday updateHoliday(
            Integer holidayId,
            String holidayName,
            LocalDate holidayDate,
            String description
    );

    void deleteHoliday(Integer holidayId);
}