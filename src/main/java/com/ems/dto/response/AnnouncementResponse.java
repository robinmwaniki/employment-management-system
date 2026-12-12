package com.ems.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class AnnouncementResponse {

    private Long id;

    private UUID publicId;

    private String title;

    private String message;

    private LocalDate publishDate;

    private LocalDate expiryDate;

}
