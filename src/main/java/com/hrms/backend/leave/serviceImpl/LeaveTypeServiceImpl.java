package com.hrms.backend.leave.serviceImpl;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;

import com.hrms.backend.identity.service.AuthorizationService;

import com.hrms.backend.leave.dto.LeaveTypeCreateRequest;
import com.hrms.backend.leave.dto.LeaveTypeUpdateRequest;
import com.hrms.backend.leave.dto.LeaveTypeResponse;

import com.hrms.backend.leave.entity.LeaveType;
import com.hrms.backend.leave.repository.LeaveTypeRepository;
import com.hrms.backend.leave.service.LeaveTypeService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
public class LeaveTypeServiceImpl implements LeaveTypeService {

    private static final int MAX_LEAVE_NAME_LENGTH = 100;

    private static final int MAX_DAYS_PER_YEAR = 366;

    private final LeaveTypeRepository leaveTypeRepository;

    private final AuthorizationService authorizationService;

    private final EntityManager entityManager;

    public LeaveTypeServiceImpl(
            LeaveTypeRepository leaveTypeRepository,
            AuthorizationService authorizationService,
            EntityManager entityManager) {

        this.leaveTypeRepository = leaveTypeRepository;
        this.authorizationService = authorizationService;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public LeaveTypeResponse createLeaveType(
            LeaveTypeCreateRequest request) {

        authorizationService.requirePermission(
                "LEAVE_TYPE_CREATE"
        );

        if (request == null) {
            throw new InvalidRequestException(
                    "Leave type request is required."
            );
        }

        String leaveName = normalizeLeaveName(
                request.leaveName()
        );

        validateLeaveConfiguration(
                request.daysPerYear(),
                request.paid()
        );

        if (leaveTypeRepository
                .existsByLeaveNameIgnoreCase(leaveName)) {

            throw new ResourceConflictException(
                    "Leave type already exists."
            );
        }

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        LeaveType leaveType = new LeaveType();

        leaveType.setLeaveName(leaveName);

        leaveType.setDaysPerYear(
                request.daysPerYear()
        );

        leaveType.setPaid(request.paid());

        leaveType.setActive(true);

        leaveType.setCreatedAt(now);

        leaveType.setUpdatedAt(now);

        return toResponse(
                leaveTypeRepository.save(leaveType)
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveTypeResponse updateLeaveType(
            Integer leaveTypeId,
            LeaveTypeUpdateRequest request) {

        authorizationService.requirePermission(
                "LEAVE_TYPE_UPDATE"
        );

        if (request == null) {

            throw new InvalidRequestException(
                    "Leave type request is required."
            );
        }

        LeaveType leaveType = requireLeaveTypeById(
                leaveTypeId
        );

        entityManager.refresh(
                leaveType,
                LockModeType.PESSIMISTIC_WRITE
        );

        String leaveName = normalizeLeaveName(
                request.leaveName()
        );

        validateLeaveConfiguration(
                request.daysPerYear(),
                request.paid()
        );

        if (request.active() == null) {

            throw new InvalidRequestException(
                    "Active status is required."
            );
        }

        if (leaveTypeRepository
                .existsByLeaveNameIgnoreCaseAndLeaveTypeIdNot(
                        leaveName,
                        leaveTypeId
                )) {

            throw new ResourceConflictException(
                    "Leave type name already exists."
            );
        }

        if (!Objects.equals(
                leaveType.getPaid(),
                request.paid()
        )) {

            if (leaveTypeRepository
                    .countLeaveTypeUsage(leaveTypeId) > 0) {

                throw new ResourceConflictException(
                        "Paid or unpaid classification cannot "
                                + "be changed because this leave "
                                + "type is already in use."
                );
            }
        }

        leaveType.setLeaveName(leaveName);

        leaveType.setDaysPerYear(
                request.daysPerYear()
        );

        leaveType.setPaid(request.paid());

        leaveType.setActive(request.active());

        leaveType.setUpdatedAt(
                Instant.now()
                        .truncatedTo(ChronoUnit.SECONDS)
        );

        return toResponse(
                leaveTypeRepository.save(leaveType)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveTypeResponse getLeaveTypeById(
            Integer leaveTypeId) {

        authorizationService.requirePermission(
                "LEAVE_TYPE_VIEW_ALL"
        );

        return toResponse(
                requireLeaveTypeById(leaveTypeId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> getAllLeaveTypes() {

        authorizationService.requirePermission(
                "LEAVE_TYPE_VIEW_ALL"
        );

        return leaveTypeRepository
                .findAllByOrderByLeaveNameAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> getActiveLeaveTypes() {

        authorizationService.requirePermission(
                "LEAVE_TYPE_VIEW"
        );

        return leaveTypeRepository
                .findByActiveTrueOrderByLeaveNameAsc()
                .stream()
                .map(this::toResponse)
                .toList();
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

    private String normalizeLeaveName(
            String leaveName) {

        if (leaveName == null || leaveName.isBlank()) {

            throw new InvalidRequestException(
                    "Leave name is required."
            );
        }

        String normalizedName = leaveName.trim();

        if (normalizedName.length()
                > MAX_LEAVE_NAME_LENGTH) {

            throw new InvalidRequestException(
                    "Leave name cannot exceed 100 characters."
            );
        }

        return normalizedName;
    }

    private void validateLeaveConfiguration(
            Integer daysPerYear,
            Boolean paid) {

        if (daysPerYear == null
                || daysPerYear < 0
                || daysPerYear > MAX_DAYS_PER_YEAR) {

            throw new InvalidRequestException(
                    "Days per year must be between 0 and 366."
            );
        }

        if (paid == null) {

            throw new InvalidRequestException(
                    "Paid status is required."
            );
        }

        if (!paid && daysPerYear != 0) {

            throw new InvalidRequestException(
                    "Unpaid leave must have zero yearly allocation."
            );
        }
    }

    private LeaveTypeResponse toResponse(
            LeaveType leaveType) {

        return new LeaveTypeResponse(

                leaveType.getLeaveTypeId(),

                leaveType.getLeaveName(),

                leaveType.getDaysPerYear(),

                leaveType.getPaid(),

                leaveType.getActive(),

                leaveType.getCreatedAt(),

                leaveType.getUpdatedAt()
        );
    }
}