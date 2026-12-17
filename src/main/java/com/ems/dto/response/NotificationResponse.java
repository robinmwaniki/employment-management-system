package com.ems.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class NotificationResponse {

    private Long id;

    private UUID publicId;

    private String title;

    private String message;

    private boolean read;

    private LocalDateTime createdAt;

}