package com.ems.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

public record AssignAccessRolesRequest(Set<@NotNull Long> roleIds, Set<@NotNull UUID> rolePublicIds) {

    public AssignAccessRolesRequest(Set<@NotNull Long> roleIds) {
        this(roleIds, Set.of());
    }
}
