package com.ems.identity.service;

import com.ems.dto.response.MeResponse;
import com.ems.entity.User;
import com.ems.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Read-only identity projection for the currently authenticated account.
 * Effective permissions are derived from persisted access-role and bundle
 * assignments; callers cannot provide or override the permission set.
 */
@Service
@RequiredArgsConstructor
public class IdentityProfileService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public MeResponse getCurrentUser(String username) {
        User user = userRepository.findWithAccessControlByUsername(username)
                .orElseThrow();

        Set<String> permissions = user.getAccessRoles() == null
                ? Set.of()
                : user.getAccessRoles().stream()
                        .filter(role -> role.getBundles() != null)
                        .flatMap(role -> role.getBundles().stream())
                        .filter(bundle -> bundle.getPermissions() != null)
                        .flatMap(bundle -> bundle.getPermissions().stream())
                        .map(permission -> permission.getCode())
                        .collect(Collectors.toCollection(TreeSet::new));

        MeResponse.MeResponseBuilder builder = MeResponse.builder()
                .userId(user.getId())
                .userPublicId(user.getPublicId())
                .username(user.getUsername())
                .role(user.getRole().name())
                .permissions(permissions);

        if (user.getEmployee() != null) {
            builder
                    .employeeId(user.getEmployee().getId())
                    .employeePublicId(user.getEmployee().getPublicId())
                    .firstName(user.getEmployee().getFirstName())
                    .lastName(user.getEmployee().getLastName())
                    .profilePhoto(user.getEmployee().getProfilePhoto());
        }

        return builder.build();
    }
}
