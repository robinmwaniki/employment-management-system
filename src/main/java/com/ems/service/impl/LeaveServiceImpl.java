package com.ems.service.impl;

import com.ems.dto.request.LeaveRequest;
import com.ems.dto.response.LeaveResponse;
import com.ems.entity.Employee;
import com.ems.entity.LeaveRequestEntity;
import com.ems.entity.LeaveStatus;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.LeaveMapper;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.LeaveRepository;
import com.ems.repository.UserRepository;
import com.ems.entity.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ems.service.interfaces.EmailService;
import com.ems.service.interfaces.LeaveService;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
    @Transactional
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRepository leaveRepository;
    private final EmployeeRepository employeeRepository;
    private final SystemLogService systemLogService;
    private final EmailService emailService;
    private final UserRepository userRepository;

    @Override
    @PreAuthorize("hasAnyAuthority('leave.create', 'leave.self.create')")
    public LeaveResponse applyLeave(LeaveRequest request) {

        Employee employee = hasAuthority("leave.create")
                ? resolveEmployeeForUpdate(request.getEmployeeId(), request.getEmployeePublicId())
                : currentEmployee();

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException(
                    "End date cannot be before the start date.");
        }

                // Only pending and approved requests block new ones; cancelled and
        // rejected requests free the dates again.
        if (leaveRepository
                .existsByEmployeeAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employee,
                        List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED),
                        request.getEndDate(),
                        request.getStartDate())) {

            throw new IllegalArgumentException(
                    "Employee already has a leave request during this period.");
        }

        LeaveRequestEntity leave = LeaveRequestEntity.builder()
                .employee(employee)
                .leaveType(request.getLeaveType())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .reason(request.getReason())
                .status(LeaveStatus.PENDING)
                .appliedDate(LocalDate.now())
                .build();

        LeaveRequestEntity savedLeave = leaveRepository.saveAndFlush(leave);

        systemLogService.saveLog(
                employee.getFirstName() + " " + employee.getLastName(),
                "EMPLOYEE",
                "APPLY LEAVE",
                "Applied for " + request.getLeaveType() + " leave");

        emailService.sendEmail(
                employee.getEmail(),
                "Leave Request Submitted",
                "Dear "
                        + employee.getFirstName()
                        + ",\n\n"
                        + "Your "
                        + request.getLeaveType()
                        + " leave request has been submitted successfully.\n\n"
                        + "Status: PENDING\n"
                        + "Start Date: " + request.getStartDate()
                        + "\nEnd Date: " + request.getEndDate()
                        + "\n\nHR will review your request.");

        return LeaveMapper.toResponse(savedLeave);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.read')")
    public Page<LeaveResponse> getAllLeaves(int page, int size) {

        Pageable pageable = PageRequest.of(page, size);

        return leaveRepository.findAll(pageable)
                .map(LeaveMapper::toResponse);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.read')")
    public LeaveResponse getLeaveById(Long id) {

        return LeaveMapper.toResponse(findLeave(id));
    }

    @Override
    @PreAuthorize("hasAuthority('leave.approve')")
    public LeaveResponse approveLeave(Long id) {

        LeaveRequestEntity leave = findLeave(id);

        requirePending(leave, "approved");

        leave.setStatus(LeaveStatus.APPROVED);

        LeaveRequestEntity saved = leaveRepository.saveAndFlush(leave);

        systemLogService.saveLog(
                "HR Admin",
                "ADMIN",
                "APPROVE LEAVE",
                "Approved leave for "
                        + leave.getEmployee().getFirstName()
                        + " "
                        + leave.getEmployee().getLastName());

        emailService.sendEmail(
                leave.getEmployee().getEmail(),
                "Leave Approved",
                "Congratulations "
                        + leave.getEmployee().getFirstName()
                        + ",\n\n"
                        + "Your leave request has been APPROVED.\n\n"
                        + "Start Date: " + leave.getStartDate()
                        + "\nEnd Date: " + leave.getEndDate());

        return LeaveMapper.toResponse(saved);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.approve')")
    public LeaveResponse rejectLeave(Long id) {

        LeaveRequestEntity leave = findLeave(id);

        requirePending(leave, "rejected");

        leave.setStatus(LeaveStatus.REJECTED);

        LeaveRequestEntity saved = leaveRepository.saveAndFlush(leave);

        systemLogService.saveLog(
                "HR Admin",
                "ADMIN",
                "REJECT LEAVE",
                "Rejected leave for "
                        + leave.getEmployee().getFirstName()
                        + " "
                        + leave.getEmployee().getLastName());

        emailService.sendEmail(
                leave.getEmployee().getEmail(),
                "Leave Rejected",
                "Dear "
                        + leave.getEmployee().getFirstName()
                        + ",\n\n"
                        + "Unfortunately your leave request has been REJECTED.\n\n"
                        + "Please contact HR for more information.");

        return LeaveMapper.toResponse(saved);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.manage')")
    public LeaveResponse cancelLeave(Long id) {

        LeaveRequestEntity leave = findLeave(id);

        if (leave.getStatus() != LeaveStatus.PENDING
                && leave.getStatus() != LeaveStatus.APPROVED) {

            throw new IllegalArgumentException(
                    "This leave request can no longer be cancelled.");
        }

        return cancel(leave);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.self.cancel')")
    public LeaveResponse cancelOwnLeave(Long leaveId, Long employeeId) {

        LeaveRequestEntity leave = findLeave(leaveId);

        // Someone else's request is reported as "not found" so that request
        // ids cannot be probed.
        if (leave.getEmployee() == null
                || !leave.getEmployee().getId().equals(currentEmployee().getId())) {

            throw new ResourceNotFoundException(
                    "Leave request not found with id: " + leaveId);
        }

        requirePending(leave, "cancelled");

        return cancel(leave);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.self.cancel')")
    public LeaveResponse cancelOwnLeave(UUID leavePublicId, Long employeeId) {
        LeaveRequestEntity leave = findLeaveByPublicId(leavePublicId);

        // Keep the same non-disclosing ownership check as the legacy numeric route.
        if (leave.getEmployee() == null
                || !leave.getEmployee().getId().equals(currentEmployee().getId())) {
            throw new ResourceNotFoundException("Leave request not found");
        }

        requirePending(leave, "cancelled");
        return cancel(leave);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.self.read')")
    public Page<LeaveResponse> getEmployeeLeaves(
            Long employeeId,
            int page,
            int size) {

        Employee employee = currentEmployee();

        Pageable pageable = PageRequest.of(page, size);

        return leaveRepository
                .findByEmployee(employee, pageable)
                .map(LeaveMapper::toResponse);
    }


    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('leave.read')")
    public Page<LeaveResponse> getEmployeeLeavesByPublicId(
            UUID employeePublicId, int page, int size) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
        Pageable pageable = PageRequest.of(page, size);
        return leaveRepository.findByEmployee(employee, pageable)
                .map(LeaveMapper::toResponse);
    }


    private boolean hasAuthority(String authority) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(granted -> authority.equals(granted.getAuthority()));
    }

    /**
     * Self-service leave operations always use the employee linked to the
     * authenticated account, never an employee ID supplied by the caller.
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

    private LeaveRequestEntity findLeave(Long id) {

        return leaveRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Leave request not found with id: " + id));
    }

    /**
     * Only a pending request can be approved, rejected or cancelled by its owner.
     */
    private void requirePending(LeaveRequestEntity leave, String action) {

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new IllegalArgumentException(
                    "Only pending leave requests can be " + action + ".");
        }
    }

    private LeaveResponse cancel(LeaveRequestEntity leave) {

        leave.setStatus(LeaveStatus.CANCELLED);

        LeaveRequestEntity saved = leaveRepository.saveAndFlush(leave);

        systemLogService.saveLog(
                leave.getEmployee().getFirstName()
                        + " "
                        + leave.getEmployee().getLastName(),
                "EMPLOYEE",
                "CANCEL LEAVE",
                "Cancelled leave request");

        emailService.sendEmail(
                leave.getEmployee().getEmail(),
                "Leave Cancelled",
                "Dear "
                        + leave.getEmployee().getFirstName()
                        + ",\n\n"
                        + "Your leave request has been cancelled successfully.");

        return LeaveMapper.toResponse(saved);
    }
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('leave.read')")
    public LeaveResponse getLeaveByPublicId(java.util.UUID publicId) {
        LeaveRequestEntity leave = findLeaveByPublicId(publicId);
        return LeaveMapper.toResponse(leave);
    }

    @Override
    @PreAuthorize("hasAuthority('leave.approve')")
    public LeaveResponse approveLeaveByPublicId(java.util.UUID publicId) {
        return approveLeave(findLeaveByPublicId(publicId).getId());
    }

    @Override
    @PreAuthorize("hasAuthority('leave.approve')")
    public LeaveResponse rejectLeaveByPublicId(java.util.UUID publicId) {
        return rejectLeave(findLeaveByPublicId(publicId).getId());
    }

    @Override
    @PreAuthorize("hasAuthority('leave.manage')")
    public LeaveResponse cancelLeaveByPublicId(java.util.UUID publicId) {
        return cancelLeave(findLeaveByPublicId(publicId).getId());
    }

    private LeaveRequestEntity findLeaveByPublicId(java.util.UUID publicId) {
        return leaveRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave request not found with public id: " + publicId));
    }

    private Employee resolveEmployeeForUpdate(Long employeeId, UUID employeePublicId) {
        if (employeeId != null && employeePublicId != null) {
            throw new IllegalArgumentException("Provide either employeeId or employeePublicId, not both.");
        }
        if (employeeId == null && employeePublicId == null) {
            throw new IllegalArgumentException("An employee identifier is required.");
        }
        if (employeeId != null) {
            return employeeRepository.findByIdForUpdate(employeeId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Employee not found with id: " + employeeId));
        }
        return employeeRepository.findByPublicIdForUpdate(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
    }

}
