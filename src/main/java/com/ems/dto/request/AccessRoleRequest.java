package com.ems.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record AccessRoleRequest(
        @NotBlank
        @Pattern(regexp = "[A-Z][A-Z0-9_]{2,79}")
        String code,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        Set<Long> bundleIds,
        Set<UUID> bundlePublicIds) {

    public AccessRoleRequest(String code, String name, String description, Set<Long> bundleIds) {
        this(code, name, description, bundleIds, Set.of());
    }
}
