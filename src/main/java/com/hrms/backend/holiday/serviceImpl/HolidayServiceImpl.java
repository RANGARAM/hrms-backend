package com.hrms.backend.holiday.serviceImpl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;

import com.hrms.backend.holiday.entity.Holiday;
import com.hrms.backend.holiday.repository.HolidayRepository;
import com.hrms.backend.holiday.service.HolidayService;

import com.hrms.backend.identity.service.AuthorizationService;

@Service
public class HolidayServiceImpl implements HolidayService {

    private static final int HOLIDAY_NAME_MAX_LENGTH = 100;

    private static final int DESCRIPTION_MAX_LENGTH = 255;

    private final HolidayRepository holidayRepository;

    private final AuthorizationService authorizationService;

    public HolidayServiceImpl(
            HolidayRepository holidayRepository,
            AuthorizationService authorizationService) {

        this.holidayRepository = holidayRepository;
        this.authorizationService = authorizationService;
    }

    @Override
    @Transactional
    public Holiday createHoliday(
            String holidayName,
            LocalDate holidayDate,
            String description) {

        authorizationService.requirePermission("HOLIDAY_CREATE");

        String normalizedName = normalizeHolidayName(holidayName);

        String normalizedDescription = normalizeDescription(description);

        validateHolidayDate(holidayDate);

        if (holidayRepository.existsByHolidayDate(holidayDate)) {
            throw new ResourceConflictException(
                    "A holiday already exists for the selected date."
            );
        }

        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        Holiday holiday = new Holiday();

        holiday.setHolidayName(normalizedName);
        holiday.setHolidayDate(holidayDate);
        holiday.setDescription(normalizedDescription);

        holiday.setCreatedAt(now);
        holiday.setUpdatedAt(now);

        return holidayRepository.save(holiday);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Holiday> getAllHolidays(Integer year) {

        authorizationService.requirePermission("HOLIDAY_VIEW");

        if (year == null) {

            return holidayRepository
                    .findAllByOrderByHolidayDateAsc();
        }

        if (year < 1000 || year > 9999) {
            throw new InvalidRequestException(
                    "A valid year is required."
            );
        }

        LocalDate from = LocalDate.of(year, 1, 1);

        LocalDate to = LocalDate.of(year, 12, 31);

        return holidayRepository
                .findByHolidayDateBetweenOrderByHolidayDateAsc(
                        from, to
                );
    }

    @Override
    @Transactional(readOnly = true)
    public Holiday getHolidayById(Integer holidayId) {

        authorizationService.requirePermission("HOLIDAY_VIEW");

        return requireHoliday(holidayId);
    }

    @Override
    @Transactional
    public Holiday updateHoliday(
            Integer holidayId,
            String holidayName,
            LocalDate holidayDate,
            String description) {

        authorizationService.requirePermission("HOLIDAY_UPDATE");

        Holiday holiday = requireHoliday(holidayId);

        String normalizedName = normalizeHolidayName(holidayName);

        String normalizedDescription = normalizeDescription(description);

        validateHolidayDate(holidayDate);

        if (holidayRepository.existsByHolidayDateAndHolidayIdNot(
                holidayDate, holidayId)) {

            throw new ResourceConflictException(
                    "A holiday already exists for the selected date."
            );
        }

        holiday.setHolidayName(normalizedName);
        holiday.setHolidayDate(holidayDate);
        holiday.setDescription(normalizedDescription);

        holiday.setUpdatedAt(
                Instant.now().truncatedTo(ChronoUnit.SECONDS)
        );

        return holidayRepository.save(holiday);
    }

    @Override
    @Transactional
    public void deleteHoliday(Integer holidayId) {

        authorizationService.requirePermission("HOLIDAY_DELETE");

        Holiday holiday = requireHoliday(holidayId);

        holidayRepository.delete(holiday);
    }

    private Holiday requireHoliday(Integer holidayId) {

        if (holidayId == null || holidayId <= 0) {
            throw new InvalidRequestException(
                    "A valid holiday ID is required."
            );
        }

        return holidayRepository.findById(holidayId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Holiday was not found."
                ));
    }

    private String normalizeHolidayName(String holidayName) {

        if (!StringUtils.hasText(holidayName)) {
            throw new InvalidRequestException(
                    "Holiday name is required."
            );
        }

        String normalizedName = holidayName.trim();

        if (normalizedName.length() > HOLIDAY_NAME_MAX_LENGTH) {
            throw new InvalidRequestException(
                    "Holiday name must be at most 100 characters."
            );
        }

        return normalizedName;
    }

    private String normalizeDescription(String description) {

        if (!StringUtils.hasText(description)) {
            return null;
        }

        String normalizedDescription = description.trim();

        if (normalizedDescription.length() > DESCRIPTION_MAX_LENGTH) {
            throw new InvalidRequestException(
                    "Description must be at most 255 characters."
            );
        }

        return normalizedDescription;
    }

    private void validateHolidayDate(LocalDate holidayDate) {

        if (holidayDate == null) {
            throw new InvalidRequestException(
                    "Holiday date is required."
            );
        }

        if (holidayDate.getYear() < 1000
                || holidayDate.getYear() > 9999) {

            throw new InvalidRequestException(
                    "A valid holiday date is required."
            );
        }
    }
}