package com.hrms.backend.leave.serviceImpl;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.util.PaginationUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;

import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.employee.repository.EmployeeRepository;

import com.hrms.backend.identity.entity.User;
import com.hrms.backend.identity.service.AuthorizationService;
import com.hrms.backend.identity.service.UserManagementService;

import com.hrms.backend.leave.dto.LeaveBalanceCreateRequest;
import com.hrms.backend.leave.dto.LeaveBalanceUpdateRequest;
import com.hrms.backend.leave.dto.LeaveBalanceResponse;

import com.hrms.backend.leave.entity.LeaveBalance;
import com.hrms.backend.leave.entity.LeaveType;

import com.hrms.backend.leave.repository.LeaveBalanceRepository;
import com.hrms.backend.leave.repository.LeaveTypeRepository;

import com.hrms.backend.leave.service.LeaveBalanceService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class LeaveBalanceServiceImpl implements LeaveBalanceService {

    private static final int MAX_ALLOCATED_DAYS = 366;

    private final LeaveBalanceRepository leaveBalanceRepository;

    private final LeaveTypeRepository leaveTypeRepository;

    private final EmployeeRepository employeeRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final EntityManager entityManager;

    public LeaveBalanceServiceImpl(
            LeaveBalanceRepository leaveBalanceRepository,
            LeaveTypeRepository leaveTypeRepository,
            EmployeeRepository employeeRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,
            EntityManager entityManager) {

        this.leaveBalanceRepository = leaveBalanceRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
        this.authorizationService = authorizationService;
        this.userManagementService = userManagementService;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveBalanceResponse createLeaveBalance(
            LeaveBalanceCreateRequest request) {

        authorizationService.requirePermission(
                "LEAVE_BALANCE_CREATE"
        );

        if (request == null) {

            throw new InvalidRequestException(
                    "Leave balance request is required."
            );
        }

        validateBalanceYear(request.balanceYear());

        validateAllocatedDays(request.allocatedDays());

        Employee employee = requireEmployeeById(
                request.employeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (employee.getStatus() != EmployeeStatus.ACTIVE) {

            throw new ResourceConflictException(
                    "Leave can be allocated only to active employees."
            );
        }

        if (request.balanceYear()
                < employee.getJoiningDate().getYear()) {

            throw new InvalidRequestException(
                    "Leave balance year cannot be before "
                            + "the employee's joining year."
            );
        }

        LeaveType leaveType = requireLeaveTypeById(
                request.leaveTypeId()
        );

        entityManager.refresh(
                leaveType,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (!Boolean.TRUE.equals(leaveType.getActive())) {

            throw new ResourceConflictException(
                    "Leave balance cannot be allocated "
                            + "for an inactive leave type."
            );
        }

        if (!Boolean.TRUE.equals(leaveType.getPaid())) {

            throw new InvalidRequestException(
                    "Unpaid leave does not require a leave balance."
            );
        }

        boolean balanceExists = leaveBalanceRepository
                .findByEmployeeIdAndLeaveType_LeaveTypeIdAndBalanceYear(
                        employee.getEmployeeId(),
                        leaveType.getLeaveTypeId(),
                        request.balanceYear()
                )
                .isPresent();

        if (balanceExists) {

            throw new ResourceConflictException(
                    "Leave balance already exists for this "
                            + "employee, leave type and year."
            );
        }

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        LeaveBalance leaveBalance = new LeaveBalance();

        leaveBalance.setEmployeeId(
                employee.getEmployeeId()
        );

        leaveBalance.setLeaveType(leaveType);

        leaveBalance.setBalanceYear(
                request.balanceYear()
        );

        leaveBalance.setAllocatedDays(
                request.allocatedDays()
        );

        leaveBalance.setUsedDays(0);

        leaveBalance.setCreatedAt(now);

        leaveBalance.setUpdatedAt(now);

        return toResponse(
                leaveBalanceRepository.save(leaveBalance)
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveBalanceResponse updateLeaveBalance(
            Integer balanceId,
            LeaveBalanceUpdateRequest request) {

        authorizationService.requirePermission(
                "LEAVE_BALANCE_UPDATE"
        );

        if (request == null) {

            throw new InvalidRequestException(
                    "Leave balance request is required."
            );
        }

        validateAllocatedDays(request.allocatedDays());

        LeaveBalance leaveBalance = requireLeaveBalanceById(
                balanceId
        );

        Employee employee = requireEmployeeById(
                leaveBalance.getEmployeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        LeaveType leaveType = leaveBalance.getLeaveType();

        entityManager.refresh(
                leaveType,
                LockModeType.PESSIMISTIC_WRITE
        );

        entityManager.refresh(
                leaveBalance,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (request.allocatedDays()
                < leaveBalance.getUsedDays()) {

            throw new ResourceConflictException(
                    "Allocated days cannot be less than used days."
            );
        }

        leaveBalance.setAllocatedDays(
                request.allocatedDays()
        );

        leaveBalance.setUpdatedAt(
                Instant.now()
                        .truncatedTo(ChronoUnit.SECONDS)
        );

        return toResponse(
                leaveBalanceRepository.save(leaveBalance)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> getEmployeeLeaveBalances(
            Integer employeeId,
            Integer balanceYear) {

        authorizationService.requirePermission(
                "LEAVE_BALANCE_VIEW_ALL"
        );

        validateBalanceYear(balanceYear);

        requireEmployeeById(employeeId);

        return leaveBalanceRepository
                .findByEmployeeIdAndBalanceYearOrderByLeaveType_LeaveNameAsc(
                        employeeId,
                        balanceYear
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> getMyLeaveBalances(
            Integer balanceYear) {

        authorizationService.requirePermission(
                "LEAVE_BALANCE_VIEW_SELF"
        );

        validateBalanceYear(balanceYear);

        Employee employee = requireCurrentEmployee();

        return leaveBalanceRepository
                .findByEmployeeIdAndBalanceYearOrderByLeaveType_LeaveNameAsc(
                        employee.getEmployeeId(),
                        balanceYear
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private Employee requireEmployeeById(
            Integer employeeId) {

        if (employeeId == null || employeeId <= 0) {

            throw new InvalidRequestException(
                    "A valid employee ID is required."
            );
        }

        return employeeRepository
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee was not found."
                        )
                );
    }

    private LeaveType requireLeaveTypeById(
            Integer leaveTypeId) {

        if (leaveTypeId == null || leaveTypeId <= 0) {

            throw new InvalidRequestException(
                    "A valid leave type ID is required."
            );
        }

        return leaveTypeRepository
                .findById(leaveTypeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Leave type was not found."
                        )
                );
    }

    private LeaveBalance requireLeaveBalanceById(
            Integer balanceId) {

        if (balanceId == null || balanceId <= 0) {

            throw new InvalidRequestException(
                    "A valid leave balance ID is required."
            );
        }

        return leaveBalanceRepository
                .findById(balanceId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Leave balance was not found."
                        )
                );
    }

    private Employee requireCurrentEmployee() {

        Integer userId =
                authorizationService.getCurrentUserId();

        User user = userManagementService
                .getUserById(userId);

        Employee employee = user.getEmployee();

        if (employee == null) {

            throw new AccessDeniedException(
                    "No employee profile is associated "
                            + "with this user."
            );
        }

        if (employee.getStatus() != EmployeeStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Employee profile is not active."
            );
        }

        return employee;
    }

    private void validateBalanceYear(
            Integer balanceYear) {

        if (balanceYear == null
                || balanceYear < 1900
                || balanceYear > 9999) {

            throw new InvalidRequestException(
                    "Balance year must be between 1900 and 9999."
            );
        }
    }

    private void validateAllocatedDays(
            Integer allocatedDays) {

        if (allocatedDays == null
                || allocatedDays < 0
                || allocatedDays > MAX_ALLOCATED_DAYS) {

            throw new InvalidRequestException(
                    "Allocated days must be between 0 and 366."
            );
        }
    }

    private LeaveBalanceResponse toResponse(
            LeaveBalance leaveBalance) {

        Integer remainingDays =
                leaveBalance.getAllocatedDays()
                        - leaveBalance.getUsedDays();

        return new LeaveBalanceResponse(

                leaveBalance.getBalanceId(),

                leaveBalance.getEmployeeId(),

                leaveBalance.getLeaveType().getLeaveTypeId(),

                leaveBalance.getLeaveType().getLeaveName(),

                leaveBalance.getBalanceYear(),

                leaveBalance.getAllocatedDays(),

                leaveBalance.getUsedDays(),

                remainingDays,

                leaveBalance.getCreatedAt(),

                leaveBalance.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveBalanceResponse> getEmployeeLeaveBalancesPaginated(
            Integer employeeId,
            Integer balanceYear, PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "LEAVE_BALANCE_VIEW_ALL"
        );

        validateBalanceYear(balanceYear);

        requireEmployeeById(employeeId);

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "balanceId"));

        return leaveBalanceRepository
                .findByEmployeeIdAndBalanceYearOrderByLeaveType_LeaveNameAsc(
                        employeeId,
                        balanceYear, pageable
                )
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveBalanceResponse> getMyLeaveBalancesPaginated(
            Integer balanceYear, PaginationRequestDto paginationRequest) {

        authorizationService.requirePermission(
                "LEAVE_BALANCE_VIEW_SELF"
        );

        validateBalanceYear(balanceYear);

        Employee employee = requireCurrentEmployee();

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "balanceId"));

        return leaveBalanceRepository
                .findByEmployeeIdAndBalanceYearOrderByLeaveType_LeaveNameAsc(
                        employee.getEmployeeId(),
                        balanceYear, pageable
                )
                .map(this::toResponse);
    }
}
