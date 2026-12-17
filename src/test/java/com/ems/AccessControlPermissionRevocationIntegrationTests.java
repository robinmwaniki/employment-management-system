package com.ems;

import com.ems.entity.AccessBundle;
import com.ems.entity.AccessRole;
import com.ems.entity.Permission;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.repository.AccessBundleRepository;
import com.ems.repository.AccessRoleRepository;
import com.ems.repository.PermissionRepository;
import com.ems.repository.UserRepository;
import com.ems.security.service.CustomUserDetails;
import com.ems.security.service.CustomUserDetailsService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies permission grants are loaded from current database assignments,
 * rather than remaining in a previously authenticated user's authorities.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessControlPermissionRevocationIntegrationTests {

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private AccessBundleRepository accessBundleRepository;

    @Autowired
    private AccessRoleRepository accessRoleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void removingPermissionFromAssignedBundleRevokesItOnNextAuthorityLoad() {
        Permission employeeRead = permissionRepository.findById("employee.read")
                .orElseThrow(() -> new AssertionError("Seeded employee.read permission is missing."));

        AccessBundle bundle = new AccessBundle();
        bundle.setCode("TEST_EMPLOYEE_READ");
        bundle.setName("Test employee read");
        bundle.setBuiltIn(false);
        bundle.setPermissions(Set.of(employeeRead));
        AccessBundle savedBundle = accessBundleRepository.saveAndFlush(bundle);

        AccessRole role = new AccessRole();
        role.setCode("TEST_EMPLOYEE_READER");
        role.setName("Test employee reader");
        role.setBuiltIn(false);
        role.setBundles(Set.of(savedBundle));
        AccessRole savedRole = accessRoleRepository.saveAndFlush(role);

        String username = "permission-revocation-" + java.util.UUID.randomUUID() + "@example.test";
        User user = User.builder()
                .username(username)
                .password("{noop}integration-test-only")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .accessRoles(Set.of(savedRole))
                .build();
        userRepository.saveAndFlush(user);
        entityManager.clear();

        CustomUserDetails beforeRevocation =
                (CustomUserDetails) userDetailsService.loadUserByUsername(username);
        assertThat(beforeRevocation.getAuthorities())
                .extracting("authority")
                .contains("employee.read");

        AccessBundle persistedBundle = accessBundleRepository
                .findWithPermissionsByPublicId(savedBundle.getPublicId())
                .orElseThrow();
        persistedBundle.getPermissions().clear();
        accessBundleRepository.saveAndFlush(persistedBundle);
        entityManager.flush();
        entityManager.clear();

        CustomUserDetails afterRevocation =
                (CustomUserDetails) userDetailsService.loadUserByUsername(username);
        assertThat(afterRevocation.getAuthorities())
                .extracting("authority")
                .doesNotContain("employee.read");
        assertThat(afterRevocation.getAuthorities())
                .extracting("authority")
                .contains("ROLE_EMPLOYEE");
    }
}
