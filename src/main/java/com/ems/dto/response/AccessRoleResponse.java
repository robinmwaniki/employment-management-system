package com.ems.dto.response;

import java.util.Set;

public record AccessRoleResponse(
        Long id,
        String code,
        String name,
        String description,
        boolean builtIn,
        Set<Long> bundleIds,
        Set<String> bundleCodes) {
}
