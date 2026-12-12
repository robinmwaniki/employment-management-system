package com.ems.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record AccessBundleRequest(
        @NotBlank
        @Pattern(regexp = "[A-Z][A-Z0-9_]{2,79}")
        String code,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @NotEmpty Set<@NotBlank String> permissionCodes) {
}
