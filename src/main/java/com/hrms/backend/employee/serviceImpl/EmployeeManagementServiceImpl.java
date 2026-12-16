package com.hrms.backend.employee.serviceImpl;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.common.util.PaginationUtils;
import com.hrms.backend.employee.dto.EmployeeResponse;
import com.hrms.backend.identity.entity.Role;
import com.hrms.backend.identity.entity.User;
import com.hrms.backend.identity.enums.RoleName;
import com.hrms.backend.identity.enums.UserStatus;
import com.hrms.backend.identity.service.RoleService;
import com.hrms.backend.identity.service.UserManagementService;
import com.hrms.backend.onboarding.repository.UserActivationTokenRepository;
import com.hrms.backend.shift.entity.Shift;
import com.hrms.backend.shift.repository.ShiftRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.hrms.backend.common.exception.InvalidRequestException;
import com.hrms.backend.common.exception.ResourceConflictException;
import com.hrms.backend.common.exception.ResourceNotFoundException;
import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.employee.enums.EmploymentType;
import com.hrms.backend.employee.repository.EmployeeRepository;
import com.hrms.backend.employee.service.EmployeeManagementService;
import com.hrms.backend.organization.repository.DepartmentRepository;
import com.hrms.backend.organization.repository.DesignationRepository;
import com.hrms.backend.organization.repository.OfficeLocationRepository;
import com.hrms.backend.identity.service.AuthorizationService;
import org.springframework.security.access.AccessDeniedException;

@Service
public class EmployeeManagementServiceImpl implements EmployeeManagementService {

	private static final int EMPLOYEE_CODE_MAX_LENGTH = 30;

	private final UserActivationTokenRepository userActivationTokenRepository;

	private static final int NAME_MAX_LENGTH = 100;

	private static final int PHONE_MAX_LENGTH = 20;

	private final EmployeeRepository employeeRepository;
	private final DepartmentRepository departmentRepository;
	private final DesignationRepository designationRepository;
	private final OfficeLocationRepository officeLocationRepository;
	private final UserManagementService userManagementService;
	private final RoleService roleService;
	private final AuthorizationService authorizationService;
	private final ShiftRepository shiftRepository;

	public EmployeeManagementServiceImpl(
			EmployeeRepository employeeRepository,
			DepartmentRepository departmentRepository,
			DesignationRepository designationRepository,
			OfficeLocationRepository officeLocationRepository,
			UserManagementService userManagementService,
			RoleService roleService,
			AuthorizationService authorizationService,
			UserActivationTokenRepository userActivationTokenRepository,
			ShiftRepository shiftRepository) {
		this.employeeRepository = employeeRepository;
		this.departmentRepository = departmentRepository;
		this.designationRepository = designationRepository;
		this.officeLocationRepository = officeLocationRepository;
		this.userManagementService = userManagementService;
		this.roleService = roleService;
		this.authorizationService = authorizationService;
		this.userActivationTokenRepository = userActivationTokenRepository;
		this.shiftRepository = shiftRepository;
	}

	@Override
	@Transactional
	public Employee createEmployee(
			String employeeCode,
			String firstName,
			String lastName,
			String phone,
			Integer departmentId,
			Integer designationId,
			Integer locationId,
			Integer shiftId,
			Integer managerId,
			EmploymentType employmentType,
			LocalDate joiningDate) {
		String normalizedCode = normalizeEmployeeCode(employeeCode);
		String normalizedFirstName = normalizeRequiredText(firstName, "First name", NAME_MAX_LENGTH);
		String normalizedLastName = normalizeRequiredText(lastName, "Last name", NAME_MAX_LENGTH);
		String normalizedPhone = normalizeRequiredText(phone, "Phone", PHONE_MAX_LENGTH);
		requireEmploymentType(employmentType);
		requireJoiningDate(joiningDate);
		if (employeeRepository.existsByEmployeeCode(normalizedCode)) {
			throw new ResourceConflictException("An employee with this employee code already exists.");
		}
		validateOrganizationAssignments(departmentId, designationId, locationId);
		validateShift(shiftId);
		validateManager(managerId, null);

		Employee employee = new Employee(
				normalizedCode,
				normalizedFirstName,
				normalizedLastName,
				normalizedPhone,
				employmentType,
				joiningDate,
				EmployeeStatus.INVITED);
		employee.setDepartmentId(departmentId);
		employee.setDesignationId(designationId);
		employee.setLocationId(locationId);
		employee.setShiftId(shiftId);
		employee.setManagerId(managerId);
		return employeeRepository.save(employee);
	}

	@Override
	@Transactional(readOnly = true)
	public Employee getEmployeeById(Integer employeeId) {
		return requireEmployee(employeeId);
	}

	@Override
	@Transactional(readOnly = true)
	public EmployeeResponse getEmployeeDetails(Integer employeeId) {
		authorizationService.requirePermission("EMPLOYEE_VIEW");
		Employee employee = requireEmployee(employeeId);

		EmployeeResponse response = new EmployeeResponse(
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
				employee.getUpdatedAt()
		);

		if (authorizationService.hasPermission("ROLE_MANAGE")) {
			userManagementService.findUserByEmployeeId(employeeId)
					.ifPresent(user -> {
						response.setUserId(user.getUserId());
						response.setEmail(user.getEmail());
						response.setUserStatus(user.getStatus());
						response.setRoles(
								roleService.getRolesForUser(user.getUserId())
						);
					});
		}
		return response;
	}

	@Override
	@Transactional(readOnly = true)
	public List<Employee> getAllEmployees() {
		return employeeRepository.findAllByOrderByEmployeeCodeAsc();
	}

	@Override
	@Transactional(readOnly = true)
	public Employee getManagerForEmployee(Integer employeeId) {
		Employee employee = requireEmployee(employeeId);
		if (employee.getManagerId() == null) {
			throw new ResourceNotFoundException("Manager was not found.");
		}
		return requireEmployee(employee.getManagerId());
	}

	@Override
	@Transactional(readOnly = true)
	public List<Employee> getEmployeesByManager(Integer managerId) {
		requireEmployee(managerId);
		return employeeRepository.findByManagerIdOrderByEmployeeCodeAsc(managerId);
	}



	@Override
	@Transactional
	public Employee updateEmployee(
			Integer employeeId,
			String employeeCode,
			String firstName,
			String lastName,
			String phone,
			Integer departmentId,
			Integer designationId,
			Integer locationId,
			Integer shiftId,
			Integer managerId,
			EmploymentType employmentType,
			LocalDate joiningDate) {
		Employee employee = requireEmployee(employeeId);
		String normalizedCode = normalizeEmployeeCode(employeeCode);
		String normalizedFirstName = normalizeRequiredText(firstName, "First name", NAME_MAX_LENGTH);
		String normalizedLastName = normalizeRequiredText(lastName, "Last name", NAME_MAX_LENGTH);
		String normalizedPhone = normalizeRequiredText(phone, "Phone", PHONE_MAX_LENGTH);
		requireEmploymentType(employmentType);
		requireJoiningDate(joiningDate);
		if (employeeRepository.existsByEmployeeCodeAndEmployeeIdNot(normalizedCode, employeeId)) {
			throw new ResourceConflictException("An employee with this employee code already exists.");
		}
		validateOrganizationAssignments(departmentId, designationId, locationId);
		validateShift(shiftId);
		validateManager(managerId, employeeId);
		Employee currentEmployee = requireCurrentEmployee();
		if (currentEmployee.getEmployeeId().equals(employeeId)) {
			throw new InvalidRequestException("He Can not update him self");
		}

		employee.setEmployeeCode(normalizedCode);
		employee.setFirstName(normalizedFirstName);
		employee.setLastName(normalizedLastName);
		employee.setPhone(normalizedPhone);
		employee.setDepartmentId(departmentId);
		employee.setDesignationId(designationId);
		employee.setLocationId(locationId);
		employee.setShiftId(shiftId);
		employee.setManagerId(managerId);
		employee.setEmploymentType(employmentType);
		employee.setJoiningDate(joiningDate);
		employee.setUpdatedAt(Instant.now());
		return employeeRepository.save(employee);
	}

	@Override
	@Transactional
	public void deactivateEmployee(Integer employeeId) {
		Employee employee = requireEmployee(employeeId);
		if (employee.getStatus() != EmployeeStatus.ACTIVE) {
			throw new InvalidRequestException("Only ACTIVE employees can be deactivated.");
		}
		List<Employee> reportingEmployees = employeeRepository.findByManagerIdAndStatusIn(employeeId, List.of(EmployeeStatus.ACTIVE, EmployeeStatus.INVITED));
		reportingEmployees.forEach(reportingEmployee -> {
			reportingEmployee.setManagerId(null);
			reportingEmployee.setUpdatedAt(Instant.now());
		});
		employeeRepository.saveAll(reportingEmployees);

		employee.setStatus(EmployeeStatus.INACTIVE);
		employee.setUpdatedAt(Instant.now());
		employeeRepository.save(employee);

		userManagementService.findUserByEmployeeId(employeeId).ifPresent(user -> userManagementService.deactivateUser(user.getUserId()));
	}

	@Override
	@Transactional
	public void markInvitedEmployeeActive(Integer employeeId) {
		Employee employee = requireEmployee(employeeId);
		if (employee.getStatus() != EmployeeStatus.INVITED) {
			throw new InvalidRequestException("Only INVITED employees can be activated through onboarding.");
		}
		employee.setStatus(EmployeeStatus.ACTIVE);
		employee.setUpdatedAt(Instant.now());
		employeeRepository.save(employee);
	}

	@Override
	@Transactional
	public void markInvitedEmployeeInactive(Integer employeeId) {
		Employee employee = requireEmployee(employeeId);
		if (employee.getStatus() != EmployeeStatus.INVITED) {
			throw new InvalidRequestException("Only INVITED employees can be cancelled through onboarding.");
		}
		employee.setStatus(EmployeeStatus.INACTIVE);
		employee.setUpdatedAt(Instant.now());
		employeeRepository.save(employee);
	}

	@Override
	@Transactional
	public void markInactiveEmployeeInvited(Integer employeeId) {
		Employee employee = requireEmployee(employeeId);
		if (employee.getStatus() != EmployeeStatus.INACTIVE) {
			throw new InvalidRequestException("Only INACTIVE employees can be reopened through onboarding.");
		}
		employee.setStatus(EmployeeStatus.INVITED);
		employee.setUpdatedAt(Instant.now());
		employeeRepository.save(employee);
	}

	@Override
	@Transactional
	public Employee updateEmployeeForReinvite(
			Integer employeeId,
			String employeeCode,
			String firstName,
			String lastName,
			String phone,
			Integer departmentId,
			Integer designationId,
			Integer locationId,
			Integer shiftId,
			Integer managerId,
			EmploymentType employmentType,
			LocalDate joiningDate) {
		Employee employee = requireEmployee(employeeId);
		if (employee.getStatus() != EmployeeStatus.INACTIVE) {
			throw new InvalidRequestException("Only INACTIVE employees can be updated for reinvite.");
		}
		return updateEmployee(
				employeeId,
				employeeCode,
				firstName,
				lastName,
				phone,
				departmentId,
				designationId,
				locationId,
				shiftId,
				managerId,
				employmentType,
				joiningDate);
	}

	@Override
	@Transactional(readOnly = true)
	public Employee getMyProfile() {
		authorizationService.requirePermission("PROFILE_VIEW_SELF");
		return requireCurrentEmployee();
	}

	@Override
	@Transactional
	public Employee updateMyProfile(String phone) {
		authorizationService.requirePermission("PROFILE_UPDATE_SELF");
		Employee employee = requireCurrentEmployee();
		String normalizedPhone = normalizeRequiredText(phone, "phone", PHONE_MAX_LENGTH);
		employee.setPhone(normalizedPhone);
		employee.setUpdatedAt(Instant.now());
		return employeeRepository.save(employee);
	}

    @Override
    @Transactional(readOnly = true)
    public Page<Employee> getMyTeamPaginated(PaginationRequestDto paginationRequest) {
        authorizationService.requirePermission("TEAM_VIEW");
        Employee currentEmployee = requireCurrentEmployee();
        Pageable pageable = PaginationUtils.createPageable(paginationRequest,
                Sort.by(Sort.Direction.ASC, "employeeCode"));
        return employeeRepository.findByManagerId(currentEmployee.getEmployeeId(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Employee> getEmployeesByManagerPaginated(Integer managerId,
            PaginationRequestDto paginationRequest) {
        requireEmployee(managerId);
        Pageable pageable = PaginationUtils.createPageable(paginationRequest,
                Sort.by(Sort.Direction.ASC, "employeeCode"));
        return employeeRepository.findByManagerId(managerId, pageable);
    }

	@Override
	@Transactional(readOnly = true)
	public List<Employee> getMyTeam() {
		authorizationService.requirePermission("TEAM_VIEW");
		Employee currentEmployee = requireCurrentEmployee();
		return employeeRepository.findByManagerIdOrderByEmployeeCodeAsc(currentEmployee.getEmployeeId());
	}

	@Override
	@Transactional(readOnly = true)
	public Employee getMyTeamMember(Integer employeeId) {
		authorizationService.requirePermission("TEAM_VIEW");
		Employee currentEmployee = requireCurrentEmployee();
		Employee teamMember = requireEmployee(employeeId);
		if (!currentEmployee.getEmployeeId().equals(teamMember.getManagerId())) {
			throw new AccessDeniedException("The selected employee does not belong to your team.");
		}
		return teamMember;
	}

	@Override
	@Transactional
	public void activateEmployee(Integer employeeId) {

		authorizationService.requirePermission("EMPLOYEE_UPDATE");

		Employee employee = requireEmployee(employeeId);

		if (employee.getStatus() != EmployeeStatus.INACTIVE) {
			throw new InvalidRequestException(
					"Only INACTIVE employees can be activated."
			);
		}

		User user = userManagementService
				.findUserByEmployeeId(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException(
						"Employee does not have a linked user account."
				));

		if (user.getStatus() != UserStatus.INACTIVE) {
			throw new InvalidRequestException(
					"Only INACTIVE user accounts can be reactivated."
			);
		}

		boolean previouslyActivated = userActivationTokenRepository
				.existsByUserUserIdAndUsedAtIsNotNull(user.getUserId());

		if (!previouslyActivated) {
			throw new InvalidRequestException(
					"The employee has not completed account activation. "
							+ "Please complete the onboarding process."
			);
		}

		employee.setStatus(EmployeeStatus.ACTIVE);
		employee.setUpdatedAt(Instant.now());

		employeeRepository.save(employee);

		userManagementService.activateUser(user.getUserId());
	}

	@Override
	@Transactional(readOnly = true)
	public List<Employee> getManagerOptions() {
		boolean authorized =
				authorizationService.hasPermission("EMPLOYEE_VIEW")
						|| authorizationService.hasPermission("EMPLOYEE_CREATE")
						|| authorizationService.hasPermission("EMPLOYEE_UPDATE")
						|| authorizationService.hasPermission("ADMIN_CREATE")
						|| authorizationService.hasPermission("HR_CREATE")
						|| authorizationService.hasPermission("MANAGER_CREATE");

		if(!authorized){
			throw new AccessDeniedException("You do not have permission to view manager options.");
		}

		return employeeRepository
				.findByStatusOrderByEmployeeCodeAsc(EmployeeStatus.ACTIVE)
				.stream()
				.filter(employee ->
						userManagementService
								.findUserByEmployeeId(employee.getEmployeeId())
								.filter(user -> user.getStatus() == UserStatus.ACTIVE)
								.filter(user-> roleService.hasRole(user.getUserId(), RoleName.MANAGER))
								.isPresent()
				)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<Shift> getMyShift() {

		Employee employee = getMyProfile();

		Integer shiftId = employee.getShiftId();

		if (shiftId == null) {
			return Optional.empty();
		}

		Shift shift = shiftRepository.findById(shiftId)
				.orElseThrow(() -> new ResourceNotFoundException(
						"Assigned shift was not found."
				));

		return Optional.of(shift);
	}

	@Override
	@Transactional
	public Page<Employee> getEmployeesPaginated(PaginationRequestDto paginationRequest, String search, EmployeeStatus status) {
		Pageable pageable = PaginationUtils.createPageable(
				paginationRequest,
				Sort.by(Sort.Direction.ASC, "employeeCode")
		);

		String normalizedSearch = search == null
				? ""
				: search.trim().toLowerCase(Locale.ROOT);

		String searchPattern = "%"
				+ normalizedSearch
				.replace("!", "!!")
				.replace("%", "!%")
				.replace("_", "!_")
				+ "%";

		return employeeRepository.findEmployeesPaginated(
				searchPattern,
				status,
				pageable
		);

	}

	private Employee requireEmployee(Integer employeeId) {
		if (employeeId == null) {
			throw new InvalidRequestException("Employee id is required.");
		}
		return employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee was not found."));
	}

	private void validateOrganizationAssignments(
			Integer departmentId,
			Integer designationId,
			Integer locationId) {
		if (departmentId != null && !departmentRepository.existsById(departmentId)) {
			throw new ResourceNotFoundException("Department was not found.");
		}
		if (designationId != null && !designationRepository.existsById(designationId)) {
			throw new ResourceNotFoundException("Designation was not found.");
		}
		if (locationId != null && !officeLocationRepository.existsById(locationId)) {
			throw new ResourceNotFoundException("Office location was not found.");
		}
	}

	private void validateManager(Integer managerId, Integer employeeId) {
		if (managerId == null) {
			return;
		}
		if (employeeId != null && managerId.equals(employeeId)) {
			throw new InvalidRequestException("An employee cannot be their own manager.");
		}

		Employee managerEmployee = employeeRepository.findById(managerId).orElseThrow(() -> new ResourceNotFoundException("Manager was not found."));

		if (managerEmployee.getStatus() != EmployeeStatus.ACTIVE) {
			throw new InvalidRequestException("Manager must be an Active employee");
		}

		User managerUser = userManagementService.findUserByEmployeeId(managerId).orElseThrow(() -> new InvalidRequestException("Manager does not have a user account."));

		if (managerUser.getStatus() != UserStatus.ACTIVE) {
			throw new InvalidRequestException("Manager must be an Active user.");
		}

		if(!roleService.hasRole(managerUser.getUserId(), RoleName.MANAGER)) {
			throw new InvalidRequestException("The selected employee does not have the MANAGER role.");
		}
	}

	private Employee requireCurrentEmployee() {
		Integer userId = authorizationService.getCurrentUserId();
		User user = userManagementService.getUserById(userId);
		Employee employee = user.getEmployee();

		if(employee == null) {
			throw new AccessDeniedException("No employee profile is associated with this user.");
		}

		if(employee.getStatus() != EmployeeStatus.ACTIVE) {
			throw new AccessDeniedException(
					"Employee profile is not active.");
		}
		return employee;
	}

	private String normalizeRequiredText(String value, String fieldLabel, int maxLength) {
		if (!StringUtils.hasText(value)) {
			throw new InvalidRequestException(fieldLabel + " is required.");
		}
		String normalized = value.trim();
		if (normalized.length() > maxLength) {
			throw new InvalidRequestException(
					fieldLabel + " must be at most " + maxLength + " characters.");
		}
		return normalized;
	}

	private String normalizeEmployeeCode(String employeeCode) {
		return normalizeRequiredText(employeeCode, "Employee code", EMPLOYEE_CODE_MAX_LENGTH);
	}

	private void requireEmploymentType(EmploymentType employmentType) {
		if (employmentType == null) {
			throw new InvalidRequestException("Employment type is required.");
		}
	}

	private void requireJoiningDate(LocalDate joiningDate) {
		if (joiningDate == null) {
			throw new InvalidRequestException("Joining date is required.");
		}
	}

	private void validateShift(Integer shiftId) {
		if (shiftId == null) {
			return;
		}
		if (shiftId <= 0) {
			throw new InvalidRequestException("A valid shift ID is required.");
		}
		if (!shiftRepository.existsById(shiftId)) {
			throw new ResourceNotFoundException(
					"Shift was not found."
			);
		}
	}
}
