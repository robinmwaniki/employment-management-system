package com.ems.controller;

import com.ems.dto.request.AttendanceRequest;
import com.ems.dto.response.AttendanceResponse;
import com.ems.service.interfaces.AttendanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.manage')")
    @PostMapping("/check-in")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceResponse checkIn(
            @Valid @RequestBody AttendanceRequest request) {

        return attendanceService.checkIn(request);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.manage')")
    @PutMapping("/check-out/{employeeId}")
    public AttendanceResponse checkOut(
            @PathVariable Long employeeId) {

        return attendanceService.checkOut(employeeId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.manage')")
    @PutMapping("/check-out/public/{employeePublicId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.manage')")
    public AttendanceResponse checkOutByPublicId(
            @PathVariable java.util.UUID employeePublicId) {
        return attendanceService.checkOutByPublicId(employeePublicId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.read')")
    @GetMapping
    public Page<AttendanceResponse> getAllAttendance(

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size) {

        return attendanceService.getAllAttendance(page, size);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.read')")
    @GetMapping("/{id}")
    public AttendanceResponse getAttendanceById(
            @PathVariable Long id) {

        return attendanceService.getAttendanceById(id);
    }


    @GetMapping("/employee/public/{employeePublicId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.read')")
    public Page<AttendanceResponse> getEmployeeAttendanceByPublicId(
            @PathVariable java.util.UUID employeePublicId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return attendanceService.getEmployeeAttendanceByPublicId(employeePublicId, page, size);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER') or hasAuthority('attendance.read')")
    @GetMapping("/public/{publicId}")
    public AttendanceResponse getAttendanceByPublicId(@PathVariable java.util.UUID publicId) {
        return attendanceService.getAttendanceByPublicId(publicId);
    }

}
