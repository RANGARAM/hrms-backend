package com.hrms.backend.attendance.scheduler;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.hrms.backend.attendance.service.AttendanceAbsenceService;

@Component
public class AttendanceScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(AttendanceScheduler.class);

    private final AttendanceAbsenceService attendanceAbsenceService;

    public AttendanceScheduler(
            AttendanceAbsenceService attendanceAbsenceService) {

        this.attendanceAbsenceService = attendanceAbsenceService;
    }

    @Scheduled(
            cron = "0 0 13 * * *",
            zone = "${hrms.attendance.time-zone:Asia/Kolkata}"
    )
    public void markExpiredAttendance() {

        Instant now =
                Instant.now().truncatedTo(ChronoUnit.SECONDS);

        int missedCheckOutCount = processMissedCheckOut(now);

        int missedCheckInCount = processMissedCheckIn(now);

        logger.info(
                "Attendance scheduler completed. " +
                        "Missed check-out: {}, Missed check-in: {}",
                missedCheckOutCount,
                missedCheckInCount
        );
    }

    private int processMissedCheckOut(Instant now) {

        List<Integer> employeeIds =
                attendanceAbsenceService
                        .getExpiredEmployeeIds(now);

        int totalUpdated = 0;

        for (Integer employeeId : employeeIds) {

            try {

                totalUpdated += attendanceAbsenceService
                        .markExpiredPendingAttendance(
                                employeeId,
                                now
                        );

            } catch (Exception exception) {

                logger.error(
                        "Failed to process missed check-out " +
                                "for employee ID: {}",
                        employeeId,
                        exception
                );
            }
        }

        return totalUpdated;
    }

    private int processMissedCheckIn(Instant now) {

        List<Integer> employeeIds =
                attendanceAbsenceService.getActiveEmployeeIds();

        int totalCreated = 0;

        for (Integer employeeId : employeeIds) {

            try {

                totalCreated += attendanceAbsenceService
                        .markAbsentForNoCheckIn(
                                employeeId,
                                now
                        );

            } catch (Exception exception) {

                logger.error(
                        "Failed to process missed check-in " +
                                "for employee ID: {}",
                        employeeId,
                        exception
                );
            }
        }

        return totalCreated;
    }
}