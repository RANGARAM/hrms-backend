package com.hrms.backend.timesheet.service;

import com.hrms.backend.common.dto.PaginationRequestDto;
import org.springframework.data.domain.Page;

import com.hrms.backend.timesheet.dto.TimesheetSubmitRequest;
import com.hrms.backend.timesheet.dto.TimesheetResponse;

import java.util.List;

public interface TimesheetService {

    TimesheetResponse submitTimesheet(
            TimesheetSubmitRequest request
    );

    List<TimesheetResponse> getMyTimesheets();

    List<TimesheetResponse> getPendingTeamTimesheets();

    TimesheetResponse approveTimesheet(
            Integer timesheetId,
            String reviewRemarks
    );

    TimesheetResponse rejectTimesheet(
            Integer timesheetId,
            String reviewRemarks
    );

    Page<TimesheetResponse> getMyTimesheetsPaginated(PaginationRequestDto paginationRequest);

    Page<TimesheetResponse> getPendingTeamTimesheetsPaginated(PaginationRequestDto paginationRequest);
}
