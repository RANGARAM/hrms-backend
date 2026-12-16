package com.hrms.backend.employee.controller;

import java.util.List;
import java.util.Locale;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.dto.PaginationResponseDto;
import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.util.PaginationUtils;
import com.hrms.backend.employee.dto.*;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.shift.dto.ShiftResponse;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.service.EmployeeManagementService;
import com.hrms.backend.identity.service.AuthorizationService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class EmployeeManagementController {

	private static final String EMPLOYEE_CREATE_PERMISSION = "EMPLOYEE_CREATE";

	private static final String EMPLOYEE_VIEW_PERMISSION = "EMPLOYEE_VIEW";

	private static final String EMPLOYEE_UPDATE_PERMISSION = "EMPLOYEE_UPDATE";

	private final EmployeeManagementService employeeManagementService;
	private final AuthorizationService authorizationService;

	public EmployeeManagementController(
			EmployeeManagementService employeeManagementService,
			AuthorizationService authorizationService) {
		this.employeeManagementService = employeeManagementService;
		this.authorizationService = authorizationService;
	}

	@PostMapping("/employees")
	@ResponseStatus(HttpStatus.CREATED)
	public EmployeeResponse createEmployee(@Valid @RequestBody EmployeeCreateRequest request) {
		authorizationService.requirePermission(EMPLOYEE_CREATE_PERMISSION);
		return toResponse(employeeManagementService.createEmployee(
				request.getEmployeeCode(),
				request.getFirstName(),
				request.getLastName(),
				request.getPhone(),
				request.getDepartmentId(),
				request.getDesignationId(),
				request.getLocationId(),
				request.getShiftId(),
				request.getManagerId(),
				request.getEmploymentType(),
				request.getJoiningDate()));
	}

	@GetMapping("/employees")
	public List<EmployeeResponse> getAllEmployees() {
		authorizationService.requirePermission(EMPLOYEE_VIEW_PERMISSION);
		return employeeManagementService.getAllEmployees().stream().map(this::toResponse).toList();
	}

	@GetMapping("/employees/{employeeId}")
	public EmployeeResponse getEmployeeById(@PathVariable Integer employeeId) {
		authorizationService.requirePermission(EMPLOYEE_VIEW_PERMISSION);
		return employeeManagementService.getEmployeeDetails(employeeId);
	}

	@GetMapping("/employees/{employeeId}/manager")
	public EmployeeResponse getManagerForEmployee(@PathVariable Integer employeeId) {
		authorizationService.requirePermission(EMPLOYEE_VIEW_PERMISSION);
		return toResponse(employeeManagementService.getManagerForEmployee(employeeId));
	}

	@GetMapping("/managers/{managerId}/employees")
	public List<EmployeeResponse> getEmployeesByManager(@PathVariable Integer managerId) {
		authorizationService.requirePermission(EMPLOYEE_VIEW_PERMISSION);
		return employeeManagementService.getEmployeesByManager(managerId).stream()
				.map(this::toResponse)
				.toList();
	}

	@GetMapping("/employees/paginated")
	public PaginationResponseDto<EmployeeResponse> getEmployeesPaginated(
			@ModelAttribute PaginationRequestDto paginationRequest,
			@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "") String status
	) {

		authorizationService.requirePermission(
				EMPLOYEE_VIEW_PERMISSION
		);

		EmployeeStatus employeeStatus = null;

		if (!status.isBlank()) {
			try {
				employeeStatus = EmployeeStatus.valueOf(
						status.trim().toUpperCase(Locale.ROOT)
				);
			} catch (IllegalArgumentException exception) {
				throw new InvalidRequestException(
						"Invalid employee status."
				);
			}
		}

		Page<Employee> employees =
				employeeManagementService.getEmployeesPaginated(
						paginationRequest,
						search,
						employeeStatus
				);

		Page<EmployeeResponse> response =
				employees.map(this::toResponse);

		return PaginationUtils.toResponse(response);
	}

	@PutMapping("/employees/{employeeId}")
	public EmployeeResponse updateEmployee(
			@PathVariable Integer employeeId,
			@Valid @RequestBody EmployeeUpdateRequest request) {
		authorizationService.requirePermission(EMPLOYEE_UPDATE_PERMISSION);
		return toResponse(employeeManagementService.updateEmployee(
				employeeId,
				request.getEmployeeCode(),
				request.getFirstName(),
				request.getLastName(),
				request.getPhone(),
				request.getDepartmentId(),
				request.getDesignationId(),
				request.getLocationId(),
				request.getShiftId(),
				request.getManagerId(),
				request.getEmploymentType(),
				request.getJoiningDate()));
	}

	@PatchMapping("/employees/{employeeId}/deactivate")
	public ResponseEntity<Void> deactivateEmployee(@PathVariable Integer employeeId) {
		authorizationService.requirePermission(EMPLOYEE_UPDATE_PERMISSION);
		employeeManagementService.deactivateEmployee(employeeId);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/employees/{employeeId}/activate")
	public ResponseEntity<Void> activateEmployee(@PathVariable Integer employeeId) {
		employeeManagementService.activateEmployee(employeeId);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/employees/me")
	public EmployeeResponse getMyProfile() {
		return toResponse(employeeManagementService.getMyProfile());
	}

    @PatchMapping("/employees/me")
	public EmployeeResponse updateMyProfile(@Valid @RequestBody EmployeeSelfUpdateRequest request) {
		return toResponse(employeeManagementService.updateMyProfile(request.getPhone()));
	}

    @GetMapping("/employees/me/team/paginated")
    public PaginationResponseDto<EmployeeResponse> getMyTeamPaginated(
            @ModelAttribute PaginationRequestDto paginationRequest) {
        return PaginationUtils.toResponse(employeeManagementService.getMyTeamPaginated(
                paginationRequest).map(this::toResponse));
    }

    @GetMapping("/managers/{managerId}/employees/paginated")
    public PaginationResponseDto<EmployeeResponse> getEmployeesByManagerPaginated(
            @PathVariable Integer managerId, @ModelAttribute PaginationRequestDto paginationRequest) {
        authorizationService.requirePermission(EMPLOYEE_VIEW_PERMISSION);
        return PaginationUtils.toResponse(employeeManagementService.getEmployeesByManagerPaginated(
                managerId, paginationRequest).map(this::toResponse));
    }

	@GetMapping("/employees/me/team")
	public List<EmployeeResponse> getMyTeam() {
		return employeeManagementService.getMyTeam().stream().map(this::toResponse).toList();
	}

	@GetMapping("/employees/manager-options")
	public List<ManagerOptionResponse> getManagerOptions() {
		return employeeManagementService.getManagerOptions().stream().map(employee -> new ManagerOptionResponse(
				employee.getEmployeeId(),
				employee.getEmployeeCode(),
				employee.getFirstName(),
				employee.getLastName()
		)).toList();
	}

	@GetMapping("/employees/me/team/{employeeId}")
	public EmployeeResponse getMyTeamMember(@PathVariable Integer employeeId) {
		return toResponse(employeeManagementService.getMyTeamMember(employeeId));
	}

	@GetMapping("/employees/me/shift")
	public ResponseEntity<ShiftResponse> getMyShift() {
		return employeeManagementService.getMyShift()
				.map(shift -> ResponseEntity.ok(
						new ShiftResponse(
								shift.getShiftId(),
								shift.getShiftName(),
								shift.getStartTime(),
								shift.getEndTime(),
								shift.getGraceMinutes(),
								shift.getCreatedAt(),
								shift.getUpdatedAt()
						)
				))
				.orElseGet(() -> ResponseEntity.noContent().build());
	}

	private EmployeeResponse toResponse(Employee employee) {
		return new EmployeeResponse(
				employee.getEmployeeId(),
				employee.getEmployeeCode(),
				employee.getFirstName(),
				employee.getLastName(),
				employee.getPhone(),
				employee.getDepartmentId(),
				employee.getDesignationId(),
				employee.getLocationId(),
				employee.getShiftId(),
				employee.getManagerId(),
				employee.getEmploymentType(),
				employee.getJoiningDate(),
				employee.getStatus(),
				employee.getCreatedAt(),
				employee.getUpdatedAt());
	}
}
