package com.hrms.backend.employee.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.hrms.backend.employee.enums.EmployeeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.employee.entity.Employee;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {

	Optional<Employee> findByEmployeeCode(String employeeCode);

	boolean existsByEmployeeCode(String employeeCode);

	boolean existsByEmployeeCodeAndEmployeeIdNot(String employeeCode, Integer employeeId);

	List<Employee> findAllByOrderByEmployeeCodeAsc();

	List<Employee> findByManagerIdOrderByEmployeeCodeAsc(Integer managerId);

    Page<Employee> findByManagerId(Integer managerId, Pageable pageable);

	boolean existsByDepartmentId(Integer departmentId);

	boolean existsByDesignationId(Integer designationId);

	boolean existsByLocationId(Integer locationId);

	List<Employee> findByStatusOrderByEmployeeCodeAsc(EmployeeStatus status);

	List<Employee> findByManagerIdAndStatusIn(Integer managerId, Collection<EmployeeStatus> statuses);

	boolean existsByShiftId(Integer shiftId);

	@Query("""
        SELECT e
        FROM Employee e
        WHERE (:status IS NULL OR e.status = :status)
        AND LOWER(CONCAT(
            e.employeeCode, ' ',
            e.firstName, ' ',
            e.lastName, ' ',
            e.phone, ' ',
            CAST(e.employmentType AS String)
        )) LIKE :search ESCAPE '!'
        """)
	Page<Employee> findEmployeesPaginated(
			@Param("search") String search,
			@Param("status") EmployeeStatus status,
			Pageable pageable
	);
}
