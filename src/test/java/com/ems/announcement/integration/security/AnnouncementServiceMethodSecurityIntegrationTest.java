package com.ems.announcement.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.AnnouncementRequest;
import com.ems.exception.ResourceNotFoundException;
import com.ems.announcement.service.AnnouncementService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies announcement permissions are enforced when services are called without controllers. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AnnouncementServiceMethodSecurityIntegrationTest {

    @Autowired
    private AnnouncementService announcementService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void announcementReadsRequireAnnouncementReadAtServiceBoundary() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> announcementService.getAllAnnouncements(0, 10));

        authenticate("announcement-reader", "announcement.read");
        assertThat(announcementService.getAllAnnouncements(0, 10)).isNotNull();
        assertThat(announcementService.getLatestAnnouncements()).isNotNull();

        authenticate("unrelated-reader", "employee.read");
        assertThrows(AccessDeniedException.class,
                () -> announcementService.getAllAnnouncements(0, 10));
        assertThrows(AccessDeniedException.class,
                () -> announcementService.getAnnouncementByPublicId(UUID.randomUUID()));
    }

    @Test
    void announcementMutationsRequireAnnouncementManageAtServiceBoundary() {
        AnnouncementRequest request = new AnnouncementRequest();
        authenticate("announcement-reader", "announcement.read");
        assertThrows(AccessDeniedException.class,
                () -> announcementService.updateAnnouncement(Long.MAX_VALUE, request));
        assertThrows(AccessDeniedException.class,
                () -> announcementService.updateAnnouncement(UUID.randomUUID(), request));
        assertThrows(AccessDeniedException.class,
                () -> announcementService.deleteAnnouncement(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> announcementService.deleteAnnouncement(UUID.randomUUID()));

        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> announcementService.deleteAnnouncement(Long.MAX_VALUE));

        authenticate("announcement-manager", "announcement.manage");
        assertThrows(ResourceNotFoundException.class,
                () -> announcementService.updateAnnouncement(Long.MAX_VALUE, request));
        assertThrows(ResourceNotFoundException.class,
                () -> announcementService.updateAnnouncement(UUID.randomUUID(), request));
        assertThrows(ResourceNotFoundException.class,
                () -> announcementService.deleteAnnouncement(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> announcementService.deleteAnnouncement(UUID.randomUUID()));
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
