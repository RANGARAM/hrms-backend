package com.hrms.backend.shift.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hrms.backend.shift.entity.Shift;

public interface ShiftRepository
        extends JpaRepository<Shift, Integer> {

    Optional<Shift> findByShiftName(String shiftName);

    boolean existsByShiftName(String shiftName);

    boolean existsByShiftNameAndShiftIdNot(
            String shiftName,
            Integer shiftId
    );

    List<Shift> findAllByOrderByShiftNameAsc();
}