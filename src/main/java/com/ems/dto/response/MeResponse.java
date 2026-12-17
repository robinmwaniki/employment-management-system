package com.ems.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.Set;
import java.util.UUID;

/**
 * Returned by GET /api/auth/me so the React app knows who is signed in,
 * the effective permissions loaded from assigned access bundles, and the
 * employee record linked to the account.
 */
@Data
@Builder
public class MeResponse {

    private Long userId;
    private UUID userPublicId;
    private String username;
    private String role;
    @Builder.Default
    private Set<String> permissions = Set.of();
    private Long employeeId;
    private UUID employeePublicId;
    private String firstName;
    private String lastName;
    private String profilePhoto;
}
