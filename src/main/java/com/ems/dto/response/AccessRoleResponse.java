package com.ems.dto.response;

import java.util.Set;
import java.util.UUID;

public record AccessRoleResponse(
        Long id,
        UUID publicId,
        String code,
        String name,
        String description,
        boolean builtIn,
        Set<Long> bundleIds,
        Set<UUID> bundlePublicIds,
        Set<String> bundleCodes) {
}
