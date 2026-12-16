package com.hrms.backend.payroll.serviceImpl;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.util.PaginationUtils;
import com.hrms.backend.common.util.PaginationSearchUtils;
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

import com.hrms.backend.payroll.dto.EmployeeSalaryCreateRequest;
import com.hrms.backend.payroll.dto.EmployeeSalaryUpdateRequest;
import com.hrms.backend.payroll.dto.EmployeeSalaryResponse;

import com.hrms.backend.payroll.entity.EmployeeSalary;
import com.hrms.backend.payroll.repository.EmployeeSalaryRepository;
import com.hrms.backend.payroll.service.EmployeeSalaryService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class EmployeeSalaryServiceImpl implements EmployeeSalaryService {

    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("9999999999.99");

    private final EmployeeSalaryRepository employeeSalaryRepository;

    private final EmployeeRepository employeeRepository;

    private final AuthorizationService authorizationService;

    private final UserManagementService userManagementService;

    private final EntityManager entityManager;

    public EmployeeSalaryServiceImpl(
            EmployeeSalaryRepository employeeSalaryRepository,
            EmployeeRepository employeeRepository,
            AuthorizationService authorizationService,
            UserManagementService userManagementService,
            EntityManager entityManager) {

        this.employeeSalaryRepository = employeeSalaryRepository;
        this.employeeRepository = employeeRepository;
        this.authorizationService = authorizationService;
        this.userManagementService = userManagementService;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmployeeSalaryResponse createSalary(
            EmployeeSalaryCreateRequest request) {

        authorizationService.requirePermission(
                "SALARY_MANAGE"
        );

        if (request == null) {

            throw new InvalidRequestException(
                    "Salary creation request is required."
            );
        }

        validateSalaryComponents(
                request.basicSalary(),
                request.allowanceAmount(),
                request.pfAmount(),
                request.insuranceAmount(),
                request.overtimeRate()
        );

        Employee employee = requireEmployeeById(
                request.employeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        validateActiveEmployee(employee);

        if (employeeSalaryRepository.existsByEmployeeId(
                employee.getEmployeeId()
        )) {

            throw new ResourceConflictException(
                    "Salary structure already exists for this employee."
            );
        }

        Instant now = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        EmployeeSalary salary = new EmployeeSalary();

        salary.setEmployeeId(
                employee.getEmployeeId()
        );

        salary.setBasicSalary(
                request.basicSalary()
        );

        salary.setAllowanceAmount(
                request.allowanceAmount()
        );

        salary.setPfAmount(
                request.pfAmount()
        );

        salary.setInsuranceAmount(
                request.insuranceAmount()
        );

        salary.setOvertimeRate(
                request.overtimeRate()
        );

        salary.setCreatedAt(now);

        salary.setUpdatedAt(now);

        return toResponse(
                employeeSalaryRepository.save(salary)
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmployeeSalaryResponse updateSalary(
            Integer salaryId,
            EmployeeSalaryUpdateRequest request) {

        authorizationService.requirePermission(
                "SALARY_MANAGE"
        );

        if (request == null) {

            throw new InvalidRequestException(
                    "Salary update request is required."
            );
        }

        validateSalaryComponents(
                request.basicSalary(),
                request.allowanceAmount(),
                request.pfAmount(),
                request.insuranceAmount(),
                request.overtimeRate()
        );

        EmployeeSalary salary = requireSalaryById(
                salaryId
        );

        Employee employee = requireEmployeeById(
                salary.getEmployeeId()
        );

        entityManager.refresh(
                employee,
                LockModeType.PESSIMISTIC_WRITE
        );

        validateActiveEmployee(employee);

        entityManager.refresh(
                salary,
                LockModeType.PESSIMISTIC_WRITE
        );

        salary.setBasicSalary(
                request.basicSalary()
        );

        salary.setAllowanceAmount(
                request.allowanceAmount()
        );

        salary.setPfAmount(
                request.pfAmount()
        );

        salary.setInsuranceAmount(
                request.insuranceAmount()
        );

        salary.setOvertimeRate(
                request.overtimeRate()
        );

        salary.setUpdatedAt(
                Instant.now()
                        .truncatedTo(ChronoUnit.SECONDS)
        );

        return toResponse(
                employeeSalaryRepository.save(salary)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeSalaryResponse getSalaryById(
            Integer salaryId) {

        authorizationService.requirePermission(
                "SALARY_VIEW_ALL"
        );

        return toResponse(
                requireSalaryById(salaryId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeSalaryResponse getSalaryByEmployeeId(
            Integer employeeId) {

        authorizationService.requirePermission(
                "SALARY_VIEW_ALL"
        );

        requireEmployeeById(employeeId);

        return toResponse(
                requireSalaryByEmployeeId(employeeId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmployeeSalaryResponse> getAllSalaries() {

        authorizationService.requirePermission(
                "SALARY_VIEW_ALL"
        );

        return employeeSalaryRepository
                .findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeSalaryResponse getMySalary() {

        authorizationService.requirePermission(
                "SALARY_VIEW_SELF"
        );

        Employee employee = requireCurrentEmployee();

        return toResponse(
                requireSalaryByEmployeeId(
                        employee.getEmployeeId()
                )
        );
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

    private EmployeeSalary requireSalaryById(
            Integer salaryId) {

        if (salaryId == null || salaryId <= 0) {

            throw new InvalidRequestException(
                    "A valid salary ID is required."
            );
        }

        return employeeSalaryRepository
                .findById(salaryId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Salary structure was not found."
                        )
                );
    }

    private EmployeeSalary requireSalaryByEmployeeId(
            Integer employeeId) {

        return employeeSalaryRepository
                .findByEmployeeId(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Salary structure was not found "
                                        + "for this employee."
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

    private void validateActiveEmployee(
            Employee employee) {

        if (employee.getStatus() != EmployeeStatus.ACTIVE) {

            throw new ResourceConflictException(
                    "Salary structure can be created or updated "
                            + "only for active employees."
            );
        }
    }

    private void validateSalaryComponents(
            BigDecimal basicSalary,
            BigDecimal allowanceAmount,
            BigDecimal pfAmount,
            BigDecimal insuranceAmount,
            BigDecimal overtimeRate) {

        validateAmount(
                basicSalary,
                "Basic salary"
        );

        if (basicSalary.compareTo(BigDecimal.ZERO) <= 0) {

            throw new InvalidRequestException(
                    "Basic salary must be greater than zero."
            );
        }

        validateAmount(
                allowanceAmount,
                "Allowance amount"
        );

        validateAmount(
                pfAmount,
                "PF amount"
        );

        validateAmount(
                insuranceAmount,
                "Insurance amount"
        );

        validateAmount(
                overtimeRate,
                "Overtime rate"
        );

        BigDecimal fixedGrossSalary =
                basicSalary.add(allowanceAmount);

        if (fixedGrossSalary.compareTo(MAX_AMOUNT) > 0) {

            throw new InvalidRequestException(
                    "Fixed gross salary exceeds "
                            + "the maximum supported amount."
            );
        }

        BigDecimal fixedDeductions =
                pfAmount.add(insuranceAmount);

        if (fixedDeductions.compareTo(fixedGrossSalary) > 0) {

            throw new InvalidRequestException(
                    "PF and insurance deductions combined "
                            + "cannot exceed fixed gross salary."
            );
        }
    }

    private void validateAmount(
            BigDecimal amount,
            String fieldName) {

        if (amount == null) {

            throw new InvalidRequestException(
                    fieldName + " is required."
            );
        }

        if (amount.compareTo(BigDecimal.ZERO) < 0) {

            throw new InvalidRequestException(
                    fieldName + " cannot be negative."
            );
        }

        if (amount.scale() > 2) {

            throw new InvalidRequestException(
                    fieldName + " cannot contain "
                            + "more than two decimal places."
            );
        }

        if (amount.compareTo(MAX_AMOUNT) > 0) {

            throw new InvalidRequestException(
                    fieldName + " exceeds "
                            + "the maximum supported amount."
            );
        }
    }

    private EmployeeSalaryResponse toResponse(
            EmployeeSalary salary) {

        BigDecimal fixedGrossSalary =
                salary.getBasicSalary()
                        .add(salary.getAllowanceAmount());

        return new EmployeeSalaryResponse(

                salary.getSalaryId(),

                salary.getEmployeeId(),

                salary.getBasicSalary(),

                salary.getAllowanceAmount(),

                salary.getPfAmount(),

                salary.getInsuranceAmount(),

                salary.getOvertimeRate(),

                fixedGrossSalary,

                salary.getCreatedAt(),

                salary.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EmployeeSalaryResponse> getAllSalariesPaginated(PaginationRequestDto paginationRequest, String search) {

        authorizationService.requirePermission(
                "SALARY_VIEW_ALL"
        );

        Pageable pageable = PaginationUtils.createPageable(paginationRequest, Sort.by(Sort.Direction.ASC, "employeeId", "salaryId"));

        return employeeSalaryRepository
                .searchPaginated(PaginationSearchUtils.containsPattern(search),
                        authorizationService.hasPermission("EMPLOYEE_VIEW"), pageable)
                .map(this::toResponse);
    }
}
