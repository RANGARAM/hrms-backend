package com.hrms.backend.holiday.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.hrms.backend.holiday.dto.HolidayCreateRequest;
import com.hrms.backend.holiday.dto.HolidayUpdateRequest;
import com.hrms.backend.holiday.dto.HolidayResponse;
import com.hrms.backend.holiday.entity.Holiday;
import com.hrms.backend.holiday.service.HolidayService;

@RestController
@RequestMapping("/api/v1/holidays")
public class HolidayController {

    private final HolidayService holidayService;

    public HolidayController(HolidayService holidayService) {
        this.holidayService = holidayService;
    }

    @PostMapping
    public ResponseEntity<HolidayResponse> createHoliday(
            @Valid @RequestBody HolidayCreateRequest request) {

        Holiday holiday = holidayService.createHoliday(
                request.holidayName(),
                request.holidayDate(),
                request.description()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(toResponse(holiday));
    }

    @GetMapping
    public ResponseEntity<List<HolidayResponse>> getAllHolidays(
            @RequestParam(name = "year", required = false)
            Integer year) {

        List<HolidayResponse> holidays = holidayService
                .getAllHolidays(year)
                .stream()
                .map(this::toResponse)
                .toList();

        return ResponseEntity.ok(holidays);
    }

    @GetMapping("/{holidayId}")
    public ResponseEntity<HolidayResponse> getHolidayById(
            @PathVariable("holidayId") Integer holidayId) {

        Holiday holiday = holidayService.getHolidayById(holidayId);

        return ResponseEntity.ok(toResponse(holiday));
    }

    @PutMapping("/{holidayId}")
    public ResponseEntity<HolidayResponse> updateHoliday(
            @PathVariable("holidayId") Integer holidayId,
            @Valid @RequestBody HolidayUpdateRequest request) {

        Holiday holiday = holidayService.updateHoliday(
                holidayId,
                request.holidayName(),
                request.holidayDate(),
                request.description()
        );

        return ResponseEntity.ok(toResponse(holiday));
    }

    @DeleteMapping("/{holidayId}")
    public ResponseEntity<Void> deleteHoliday(
            @PathVariable("holidayId") Integer holidayId) {

        holidayService.deleteHoliday(holidayId);

        return ResponseEntity.noContent().build();
    }

    private HolidayResponse toResponse(Holiday holiday) {

        return new HolidayResponse(
                holiday.getHolidayId(),
                holiday.getHolidayName(),
                holiday.getHolidayDate(),
                holiday.getDescription(),
                holiday.getCreatedAt(),
                holiday.getUpdatedAt()
        );
    }
}