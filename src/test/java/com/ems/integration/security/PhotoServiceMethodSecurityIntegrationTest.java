package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.service.interfaces.PhotoService;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies staff and principal-bound employee photo operations have separate permissions. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PhotoServiceMethodSecurityIntegrationTest {

    @Autowired
    private PhotoService photoService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void staffPhotoOperationsRequireEmployeeReadOrUpdate() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> photoService.findPhoto(Long.MAX_VALUE));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> photoService.findPhoto(UUID.randomUUID()));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> photoService.storePhoto(Long.MAX_VALUE, emptyPhoto()));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> photoService.storePhoto(UUID.randomUUID(), emptyPhoto()));

        authenticate("photo-self-only", "employee.self.read", "employee.self.update");
        assertThrows(AccessDeniedException.class,
                () -> photoService.findPhoto(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> photoService.findPhoto(UUID.randomUUID()));
        assertThrows(AccessDeniedException.class,
                () -> photoService.storePhoto(Long.MAX_VALUE, emptyPhoto()));
        assertThrows(AccessDeniedException.class,
                () -> photoService.storePhoto(UUID.randomUUID(), emptyPhoto()));
    }

    @Test
    @Transactional
    void employeePhotoOperationsRequireSelfAuthorities() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> photoService.findOwnPhoto("missing-user"));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> photoService.storeOwnPhoto("missing-user", emptyPhoto()));

        authenticate("photo-staff-only", "employee.read", "employee.update");
        assertThrows(AccessDeniedException.class,
                () -> photoService.findOwnPhoto("missing-user"));
        assertThrows(AccessDeniedException.class,
                () -> photoService.storeOwnPhoto("missing-user", emptyPhoto()));
    }

    private MockMultipartFile emptyPhoto() {
        return new MockMultipartFile("file", "photo.png", "image/png", new byte[0]);
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
