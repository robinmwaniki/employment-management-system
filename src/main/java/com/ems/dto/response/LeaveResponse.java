package com.ems.dto.response;

import com.ems.entity.LeaveStatus;
import com.ems.entity.LeaveType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class LeaveResponse {

    private Long id;

    private UUID publicId;

    private UUID employeePublicId;

    private Long employeeId;

    private String employeeName;

    private LeaveType leaveType;

    private LocalDate startDate;

    private LocalDate endDate;

    private String reason;

    private LeaveStatus status;

    private LocalDate appliedDate;
}