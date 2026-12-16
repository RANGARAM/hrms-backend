package com.hrms.backend.employee.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.hrms.backend.common.dto.PaginationRequestDto;
import com.hrms.backend.employee.entity.Employee;
import com.hrms.backend.employee.enums.EmployeeStatus;
import com.hrms.backend.employee.enums.EmploymentType;
import com.hrms.backend.employee.dto.EmployeeResponse;
import com.hrms.backend.shift.entity.Shift;
import org.springframework.data.domain.Page;

public interface 	EmployeeManagementService {

	Employee createEmployee(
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
			LocalDate joiningDate);

	Employee getEmployeeById(Integer employeeId);

	EmployeeResponse getEmployeeDetails(Integer employeeId);

	List<Employee> getAllEmployees();

	Employee getManagerForEmployee(Integer employeeId);

	List<Employee> getEmployeesByManager(Integer managerId);

	Employee updateEmployee(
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
			LocalDate joiningDate);

	void deactivateEmployee(Integer employeeId);

	/**
	 * Completes onboarding activation by transitioning an INVITED employee to ACTIVE.
	 * Not part of the public Employee Management deactivate/CRUD lifecycle API.
	 */
	void markInvitedEmployeeActive(Integer employeeId);

	/**
	 * Cancels or expires an invite by transitioning an INVITED employee to INACTIVE.
	 */
	void markInvitedEmployeeInactive(Integer employeeId);

	/**
	 * Reopens a cancelled/expired invite by transitioning an INACTIVE employee to INVITED.
	 */
	void markInactiveEmployeeInvited(Integer employeeId);

	Employee updateEmployeeForReinvite(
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
			LocalDate joiningDate);

	Employee getMyProfile();

	Employee updateMyProfile(String phone);

    Page<Employee> getMyTeamPaginated(PaginationRequestDto paginationRequest);

    Page<Employee> getEmployeesByManagerPaginated(Integer managerId,
            PaginationRequestDto paginationRequest);

	List<Employee> getMyTeam();

	Employee getMyTeamMember(Integer employeeId);

	void activateEmployee(Integer employeeId);

	List<Employee> getManagerOptions();

	Optional<Shift> getMyShift();

	Page<Employee> getEmployeesPaginated(
			PaginationRequestDto paginationRequest,
			String search,
			EmployeeStatus status
	);
}
