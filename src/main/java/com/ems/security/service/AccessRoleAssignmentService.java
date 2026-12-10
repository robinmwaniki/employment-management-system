package com.ems.security.service;

import com.ems.entity.AccessRole;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;

/**
 * Keeps the compatibility role and its built-in fine-grained access role in sync.
 * Custom access roles are preserved when a user's built-in role is assigned.
 */
@Service
@RequiredArgsConstructor
public class AccessRoleAssignmentService {

    private final AccessRoleRepository accessRoleRepository;

    public void synchronizeBuiltInRole(User user) {
        Role legacyRole = user.getRole();
        if (legacyRole == null) {
            throw new IllegalArgumentException("A user must have a compatibility role.");
        }

        AccessRole builtInRole = accessRoleRepository.findByCode(legacyRole.name())
                .orElseThrow(() -> new IllegalStateException(
                        "Required built-in access role is missing: " + legacyRole.name()));

        var assignedRoles = user.getAccessRoles() == null
                ? new LinkedHashSet<AccessRole>()
                : new LinkedHashSet<>(user.getAccessRoles());

        assignedRoles.removeIf(existing ->
                existing.isBuiltIn() && !existing.getCode().equals(builtInRole.getCode()));
        assignedRoles.add(builtInRole);
        user.setAccessRoles(assignedRoles);
    }
}
