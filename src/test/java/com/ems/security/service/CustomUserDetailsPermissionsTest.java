package com.ems.security.service;

import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class CustomUserDetailsPermissionsTest {

    @Test
    void preservesLegacyRoleAndAddsEffectivePermissionsFromAssignedBundles() {
        Permission permission = new Permission();
        permission.setCode("employee.read");
        permission.setDomain("employee");
        permission.setAction("read");
        permission.setDescription("View employee records");

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("HR_OPERATIONS");
        bundle.setName("HR operations");
        bundle.setBuiltIn(true);
        bundle.setPermissions(Set.of(permission));

        AccessRole accessRole = new AccessRole();
        accessRole.setCode("ROLE_HR_MANAGER");
        accessRole.setName("HR manager");
        accessRole.setBuiltIn(true);
        accessRole.setBundles(Set.of(bundle));

        User user = User.builder()
                .username("hr.manager")
                .password("encoded")
                .role(Role.ROLE_HR_MANAGER)
                .enabled(true)
                .accessRoles(Set.of(accessRole))
                .build();

        CustomUserDetails details = new CustomUserDetails(user, false);
        Set<String> authorities = details.getAuthorities().stream()
                .map(SimpleGrantedAuthority.class::cast)
                .map(SimpleGrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertThat(authorities).contains("ROLE_HR_MANAGER", "employee.read");
    }

    @Test
    void keepsLegacyRoleWhenNoAccessRoleHasBeenBackfilled() {
        User user = User.builder()
                .username("existing.employee")
                .password("encoded")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .build();

        CustomUserDetails details = new CustomUserDetails(user, false);

        assertThat(details.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_EMPLOYEE");
    }
}