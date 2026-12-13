package com.hrms.backend.shift.dto;

import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ShiftCreateRequest {

    @NotBlank(message = "Shift name is required.")
    @Size(max = 100, message = "Shift name cannot exceed 100 characters.")
    private String shiftName;

    @NotNull(message = "Start time is required.")
    private LocalTime startTime;

    @NotNull(message = "End time is required.")
    private LocalTime endTime;

    @NotNull(message = "Grace minutes are required.")
    @Min(value = 0, message = "Grace minutes cannot be negative.")
    @Max(value = 30, message = "Grace minutes cannot exceed 30.")
    private Integer graceMinutes = 0;

    public ShiftCreateRequest() {
    }

    public ShiftCreateRequest(
            String shiftName,
            LocalTime startTime,
            LocalTime endTime,
            Integer graceMinutes) {

        this.shiftName = shiftName;
        this.startTime = startTime;
        this.endTime = endTime;
        this.graceMinutes = graceMinutes;
    }

    public String getShiftName() {
        return shiftName;
    }

    public void setShiftName(String shiftName) {
        this.shiftName = shiftName;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public Integer getGraceMinutes() {
        return graceMinutes;
    }

    public void setGraceMinutes(Integer graceMinutes) {
        this.graceMinutes = graceMinutes;
    }
}