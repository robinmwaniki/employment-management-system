package com.ems.dto.request;

import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class PerformanceRequest {

    /** Legacy numeric identifier retained for compatibility. */
    private Long employeeId;

    private UUID employeePublicId;

    private LocalDate reviewDate;

    private String reviewer;

    private Integer rating;

    private String comments;

    private String goals;
}
