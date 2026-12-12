package com.ems.dto.response;

import java.util.Set;

public record AccessBundleResponse(
        Long id,
        String code,
        String name,
        String description,
        boolean builtIn,
        Set<String> permissionCodes) {
}
