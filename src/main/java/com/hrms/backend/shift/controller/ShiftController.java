package com.hrms.backend.shift.controller;


import com.hrms.backend.shift.dto.ShiftCreateRequest;
import com.hrms.backend.shift.dto.ShiftResponse;
import com.hrms.backend.shift.dto.ShiftUpdateRequest;
import com.hrms.backend.shift.entity.Shift;
import com.hrms.backend.shift.service.ShiftService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shifts")
public class ShiftController {
    private final ShiftService shiftService;

    public ShiftController(ShiftService shiftService) {
        this.shiftService = shiftService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse createShift(@Valid @RequestBody ShiftCreateRequest request) {
        return toResponse(shiftService.createShift(
                request.getShiftName(),
                request.getStartTime(),
                request.getEndTime(),
                request.getGraceMinutes()
        ));
    }

    @GetMapping
    public List<ShiftResponse> getAllShifts() {
        return shiftService.getAllShifts().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{shiftId}")
    public ShiftResponse getShiftById(
            @PathVariable Integer shiftId) {

        return toResponse(
                shiftService.getShiftById(shiftId)
        );
    }

    @PutMapping("/{shiftId}")
    public ShiftResponse updateShift(
            @PathVariable Integer shiftId,
            @Valid @RequestBody ShiftUpdateRequest request) {

        return toResponse(shiftService.updateShift(
                shiftId,
                request.getShiftName(),
                request.getStartTime(),
                request.getEndTime(),
                request.getGraceMinutes()
        ));
    }

    @DeleteMapping("/{shiftId}")
    public ResponseEntity<Void> deleteShift(
            @PathVariable Integer shiftId) {

        shiftService.deleteShift(shiftId);

        return ResponseEntity.noContent().build();
    }


    private ShiftResponse toResponse(Shift shift) {

        return new ShiftResponse(
                shift.getShiftId(),
                shift.getShiftName(),
                shift.getStartTime(),
                shift.getEndTime(),
                shift.getGraceMinutes(),
                shift.getCreatedAt(),
                shift.getUpdatedAt()
        );
    }

}
