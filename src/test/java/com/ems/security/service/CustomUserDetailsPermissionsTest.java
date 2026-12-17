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

    @Test
    void unionsPermissionsAcrossMultipleBundlesAndAssignedRoles() {
        Permission employeeRead = permission("employee.read", "employee", "read");
        Permission payrollRead = permission("payroll.read", "payroll", "read");
        Permission leaveApprove = permission("leave.approve", "leave", "approve");

        AccessBundle employeeBundle = bundle("EMPLOYEE_READ", Set.of(employeeRead));
        AccessBundle payrollBundle = bundle("PAYROLL_READ", Set.of(payrollRead));
        AccessBundle leaveBundle = bundle("LEAVE_APPROVAL", Set.of(leaveApprove));

        AccessRole hrRole = new AccessRole();
        hrRole.setCode("CUSTOM_HR");
        hrRole.setName("Custom HR");
        hrRole.setBuiltIn(false);
        hrRole.setBundles(Set.of(employeeBundle, payrollBundle));

        AccessRole payrollAndLeaveRole = new AccessRole();
        payrollAndLeaveRole.setCode("CUSTOM_PAYROLL_LEAVE");
        payrollAndLeaveRole.setName("Custom payroll and leave");
        payrollAndLeaveRole.setBuiltIn(false);
        payrollAndLeaveRole.setBundles(Set.of(payrollBundle, leaveBundle));

        User user = User.builder()
                .username("multi-bundle-user")
                .password("encoded")
                .role(Role.ROLE_HR_MANAGER)
                .enabled(true)
                .accessRoles(Set.of(hrRole, payrollAndLeaveRole))
                .build();

        Set<String> authorities = new CustomUserDetails(user, false).getAuthorities().stream()
                .map(SimpleGrantedAuthority.class::cast)
                .map(SimpleGrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertThat(authorities).containsExactlyInAnyOrder(
                "ROLE_HR_MANAGER", "employee.read", "payroll.read", "leave.approve");
    }

    private Permission permission(String code, String domain, String action) {
        Permission permission = new Permission();
        permission.setCode(code);
        permission.setDomain(domain);
        permission.setAction(action);
        permission.setDescription("Permission union test fixture.");
        return permission;
    }

    private AccessBundle bundle(String code, Set<Permission> permissions) {
        AccessBundle bundle = new AccessBundle();
        bundle.setCode(code);
        bundle.setName(code);
        bundle.setBuiltIn(false);
        bundle.setPermissions(permissions);
        return bundle;
    }

}
