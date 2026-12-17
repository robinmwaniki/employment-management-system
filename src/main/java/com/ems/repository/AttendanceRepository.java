package com.ems.repository;

import com.ems.entity.Attendance;
import com.ems.entity.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

import java.util.UUID;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByPublicId(UUID publicId);

    Optional<Attendance> findByEmployeeAndAttendanceDate(
            Employee employee,
            LocalDate attendanceDate
    );

    Page<Attendance> findByEmployee(Employee employee, Pageable pageable);
    long countByAttendanceDate(LocalDate attendanceDate);

    long countByAttendanceDateAndLate(
            LocalDate attendanceDate,
            boolean late);

}