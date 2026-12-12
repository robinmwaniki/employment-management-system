package com.ems.dto.request;

import lombok.Data;

import java.util.UUID;

@Data
public class AttendanceRequest {

    /** Legacy numeric identifier retained for compatibility. */
    private Long employeeId;

    private UUID employeePublicId;
}
