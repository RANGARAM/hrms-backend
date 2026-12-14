package com.hrms.backend.attendance.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.hrms.backend.attendance.dto.AttendanceResponse;
import com.hrms.backend.attendance.service.AttendanceService;

@RestController
@RequestMapping("/api/v1")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(
            AttendanceService attendanceService) {

        this.attendanceService = attendanceService;
    }

    @PostMapping("/attendance/check-in")
    public ResponseEntity<AttendanceResponse> checkIn() {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(attendanceService.checkIn());
    }

    @PostMapping("/attendance/check-out")
    public ResponseEntity<AttendanceResponse> checkOut() {

        return ResponseEntity.ok(
                attendanceService.checkOut()
        );
    }

    @GetMapping("/attendance/me")
    public ResponseEntity<List<AttendanceResponse>> getMyAttendance(

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) {

        return ResponseEntity.ok(
                attendanceService.getMyAttendance(from, to)
        );
    }

    @GetMapping("/employees/{employeeId}/attendance")
    public ResponseEntity<List<AttendanceResponse>> getEmployeeAttendance(

            @PathVariable Integer employeeId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) {

        return ResponseEntity.ok(
                attendanceService.getEmployeeAttendance(
                        employeeId, from, to
                )
        );
    }
}