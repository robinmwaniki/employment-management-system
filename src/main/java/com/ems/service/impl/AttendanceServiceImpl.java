package com.ems.service.impl;

import com.ems.dto.request.AttendanceRequest;
import com.ems.dto.response.AttendanceResponse;
import com.ems.entity.Attendance;
import com.ems.entity.Employee;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.AttendanceMapper;
import com.ems.repository.AttendanceRepository;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.UserRepository;
import com.ems.entity.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ems.service.interfaces.AttendanceService;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
    @Transactional
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;
    private final SystemLogService systemLogService;
    private final UserRepository userRepository;

    @Override
    @PreAuthorize("hasAnyAuthority('attendance.manage', 'attendance.self.check-in')")
    public AttendanceResponse checkIn(AttendanceRequest request) {

        Employee employee = hasAuthority("attendance.self.check-in")
                ? currentEmployee()
                : resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        LocalDate today = LocalDate.now();

        attendanceRepository.findByEmployeeAndAttendanceDate(employee, today)
                .ifPresent(a -> {
                    throw new IllegalArgumentException(
                            "Employee has already checked in today.");
                });

        LocalDateTime checkInTime = LocalDateTime.now();

        boolean late = checkInTime.toLocalTime()
                .isAfter(LocalTime.of(8, 0));

        Attendance attendance = Attendance.builder()
                .employee(employee)
                .attendanceDate(today)
                .checkInTime(checkInTime)
                .late(late)
                .overtime(false)
                .build();

        Attendance savedAttendance = attendanceRepository.saveAndFlush(attendance);

        // ===== System Log =====
        systemLogService.saveLog(
                employee.getFirstName() + " " + employee.getLastName(),
                "EMPLOYEE",
                "CHECK IN",
                "Checked in at " + savedAttendance.getCheckInTime());

        return AttendanceMapper.toResponse(savedAttendance);
    }

    @Override
    @PreAuthorize("hasAuthority('attendance.manage')")
    public AttendanceResponse checkOutByPublicId(UUID employeePublicId) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
        return checkOut(employee.getId());
    }

    @Override
    @PreAuthorize("hasAnyAuthority('attendance.manage', 'attendance.self.check-out')")
    public AttendanceResponse checkOut(Long employeeId) {

        Employee employee = hasAuthority("attendance.self.check-out")
                ? currentEmployee()
                : employeeRepository.findById(employeeId).orElseThrow(() ->
                        new ResourceNotFoundException("Employee not found with id: " + employeeId));

        Attendance attendance =
                attendanceRepository.findByEmployeeAndAttendanceDate(
                                employee,
                                LocalDate.now())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Employee has not checked in today."));

        if (attendance.getCheckOutTime() != null) {
            throw new IllegalArgumentException(
                    "Employee has already checked out.");
        }

        LocalDateTime checkOutTime = LocalDateTime.now();

        attendance.setCheckOutTime(checkOutTime);

        Duration workingHours =
                Duration.between(
                        attendance.getCheckInTime(),
                        checkOutTime);

        attendance.setWorkingHours(workingHours);

        attendance.setOvertime(
                workingHours.toHours() > 8
        );

        Attendance updatedAttendance =
                attendanceRepository.saveAndFlush(attendance);

        // ===== System Log =====
        systemLogService.saveLog(
                employee.getFirstName() + " " + employee.getLastName(),
                "EMPLOYEE",
                "CHECK OUT",
                "Checked out at " + updatedAttendance.getCheckOutTime());

        return AttendanceMapper.toResponse(updatedAttendance);
    }

    @Override
    @PreAuthorize("hasAuthority('attendance.read')")
    public Page<AttendanceResponse> getAllAttendance(
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size);

        return attendanceRepository.findAll(pageable)
                .map(AttendanceMapper::toResponse);
    }

    @Override
    @PreAuthorize("hasAuthority('attendance.self.read')")
    public Page<AttendanceResponse> getEmployeeAttendance(
            Long employeeId,
            int page,
            int size) {

        Employee employee = currentEmployee();

        Pageable pageable = PageRequest.of(page, size);

        return attendanceRepository.findByEmployee(employee, pageable)
                .map(AttendanceMapper::toResponse);
    }


    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('attendance.read')")
    public Page<AttendanceResponse> getEmployeeAttendanceByPublicId(
            UUID employeePublicId, int page, int size) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
        Pageable pageable = PageRequest.of(page, size);
        return attendanceRepository.findByEmployee(employee, pageable)
                .map(AttendanceMapper::toResponse);
    }

    @Override
    @PreAuthorize("hasAuthority('attendance.read')")
    public AttendanceResponse getAttendanceById(Long id) {

        Attendance attendance =
                attendanceRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Attendance not found with id: " + id));

        return AttendanceMapper.toResponse(attendance);
    }
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('attendance.read')")
    public AttendanceResponse getAttendanceByPublicId(java.util.UUID publicId) {
        Attendance attendance = attendanceRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Attendance not found with public id: " + publicId));
        return AttendanceMapper.toResponse(attendance);
    }


    private boolean hasAuthority(String authority) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(granted -> authority.equals(granted.getAuthority()));
    }

    /**
     * Self-service attendance always uses the employee linked to the authenticated
     * account. Caller-supplied employee identifiers are ignored for self operations.
     */
    private Employee currentEmployee() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ResourceNotFoundException("Authenticated employee not found.");
        }
        User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getEmployee() == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        return user.getEmployee();
    }

    private Employee resolveEmployee(Long employeeId, UUID employeePublicId) {
        if (employeeId != null && employeePublicId != null) {
            throw new IllegalArgumentException("Provide either employeeId or employeePublicId, not both.");
        }
        if (employeeId == null && employeePublicId == null) {
            throw new IllegalArgumentException("An employee identifier is required.");
        }
        if (employeeId != null) {
            return employeeRepository.findById(employeeId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Employee not found with id: " + employeeId));
        }
        return employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
    }

}
