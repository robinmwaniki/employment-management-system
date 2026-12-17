package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AccessBundleRequest;
import com.ems.security.service.AccessAdministrationService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Ensures access-administration service methods cannot be invoked by bypassing
 * the controller-level permission checks.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessAdministrationServiceMethodSecurityIntegrationTest {

    @Autowired
    private AccessAdministrationService accessAdministrationService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void accessCatalogueReadsRequireAccessReadOrAccessManage() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> accessAdministrationService.getPermissions());

        authenticate("access-reader", "access.read");
        assertThat(accessAdministrationService.getPermissions()).isNotEmpty();

        authenticate("employee-reader", "employee.read");
        assertThrows(AccessDeniedException.class,
                () -> accessAdministrationService.getPermissions());
    }

    @Test
    @Transactional
    void accessBundleMutationsRequireAccessManageAtServiceBoundary() {
        String code = "SERVICE_SECURITY_BUNDLE_"
                + UUID.randomUUID().toString().replace("-", "");

        AccessBundleRequest request = new AccessBundleRequest(
                code,
                "Service security test bundle",
                "Synthetic bundle proving service-layer permission enforcement.",
                Set.of("employee.read"));

        authenticate("access-reader", "access.read");
        assertThrows(AccessDeniedException.class,
                () -> accessAdministrationService.createBundle(request));

        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> accessAdministrationService.createBundle(request));

        authenticate("access-manager", "access.manage");
        var created = accessAdministrationService.createBundle(request);
        assertThat(created.code()).isEqualTo(code);
    }

    private void authenticate(String username, String permission) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
                                new SimpleGrantedAuthority(permission))));
    }
}
