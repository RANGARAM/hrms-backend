package com.hrms.backend.holiday.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.holiday.entity.Holiday;

public interface HolidayRepository
        extends JpaRepository<Holiday, Integer> {

    boolean existsByHolidayDate(LocalDate holidayDate);

    boolean existsByHolidayDateAndHolidayIdNot(
            LocalDate holidayDate,
            Integer holidayId
    );

    List<Holiday> findAllByOrderByHolidayDateAsc();

    List<Holiday> findByHolidayDateBetweenOrderByHolidayDateAsc(
            LocalDate from,
            LocalDate to
    );
}