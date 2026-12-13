package com.hrms.backend.shift.dto;

import java.time.Instant;
import java.time.LocalTime;

public class ShiftResponse {

    private Integer shiftId;

    private String shiftName;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer graceMinutes;

    private Instant createdAt;

    private Instant updatedAt;

    public ShiftResponse() {
    }

    public ShiftResponse(
            Integer shiftId,
            String shiftName,
            LocalTime startTime,
            LocalTime endTime,
            Integer graceMinutes,
            Instant createdAt,
            Instant updatedAt) {

        this.shiftId = shiftId;
        this.shiftName = shiftName;
        this.startTime = startTime;
        this.endTime = endTime;
        this.graceMinutes = graceMinutes;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Integer getShiftId() {
        return shiftId;
    }

    public void setShiftId(Integer shiftId) {
        this.shiftId = shiftId;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}