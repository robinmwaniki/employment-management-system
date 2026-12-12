package com.ems.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record AssignAccessRolesRequest(Set<@NotNull Long> roleIds) {
}
