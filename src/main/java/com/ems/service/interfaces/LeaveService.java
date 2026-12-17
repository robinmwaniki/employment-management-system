package com.ems.service.interfaces;

import com.ems.dto.request.LeaveRequest;
import com.ems.dto.response.LeaveResponse;
import org.springframework.data.domain.Page;
import java.util.UUID;

public interface LeaveService {

    LeaveResponse applyLeave(LeaveRequest request);

    Page<LeaveResponse> getAllLeaves(int page, int size);

    Page<LeaveResponse> getEmployeeLeaves(
            Long employeeId,
            int page,
            int size);

    Page<LeaveResponse> getEmployeeLeavesByPublicId(
            UUID employeePublicId,
            int page,
            int size);

    LeaveResponse getLeaveById(Long id);

    LeaveResponse approveLeave(Long id);

    LeaveResponse rejectLeave(Long id);

    /** Staff cancellation of any pending or approved request. */
    LeaveResponse cancelLeave(Long id);

    /**
     * Employee self-service cancellation: only the owner, and only while the
     * request is still pending.
     */
    LeaveResponse cancelOwnLeave(Long leaveId, Long employeeId);

    /** UUID-addressed employee self-service cancellation. */
    LeaveResponse cancelOwnLeave(UUID leavePublicId, Long employeeId);

    LeaveResponse getLeaveByPublicId(UUID publicId);
    LeaveResponse approveLeaveByPublicId(UUID publicId);
    LeaveResponse rejectLeaveByPublicId(UUID publicId);
    LeaveResponse cancelLeaveByPublicId(UUID publicId);

}