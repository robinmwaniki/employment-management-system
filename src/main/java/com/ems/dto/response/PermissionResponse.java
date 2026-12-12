package com.ems.dto.response;

public record PermissionResponse(
        String code,
        String domain,
        String action,
        String description) {
}
