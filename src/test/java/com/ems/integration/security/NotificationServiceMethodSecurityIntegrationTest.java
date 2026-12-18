package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.NotificationService;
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

/** Verifies staff and employee notification operations are protected at the service boundary. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationServiceMethodSecurityIntegrationTest {

    @Autowired
    private NotificationService notificationService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void staffAndEmployeeNotificationReadsRequireTheirOwnAuthorities() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> notificationService.getLatestNotifications());

        authenticate("notification-reader", "notification.read");
        assertThat(notificationService.getLatestNotifications()).isNotNull();
        notificationService.getUnreadCount();
        assertThrows(AccessDeniedException.class,
                () -> notificationService.getLatestNotificationsForEmployee(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.getUnreadCountForEmployee(Long.MAX_VALUE));

        authenticate("notification-self-reader", "notification.self.read");
        assertThrows(AccessDeniedException.class,
                () -> notificationService.getLatestNotificationsForEmployee(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.getUnreadCountForEmployee(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.getOwnNotifications());
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.getOwnUnreadCount());
        assertThrows(AccessDeniedException.class,
                () -> notificationService.getLatestNotifications());
    }

    @Test
    @Transactional
    void staffAndEmployeeNotificationMutationsRequireTheirOwnAuthorities() {
        authenticate("notification-reader", "notification.read");
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsRead(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsReadByPublicId(UUID.randomUUID()));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAllAsRead());
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsReadForEmployee(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAllAsReadForEmployee(Long.MAX_VALUE));

        authenticate("notification-manager", "notification.manage");
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markAsRead(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markAsReadByPublicId(UUID.randomUUID()));
        notificationService.markAllAsRead();
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsReadForEmployee(Long.MAX_VALUE, Long.MAX_VALUE));

        authenticate("notification-self-manager", "notification.self.manage");
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsReadForEmployee(Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsReadForEmployeeByPublicId(UUID.randomUUID(), Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAllAsReadForEmployee(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markOwnNotificationAsRead(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markOwnNotificationAsReadByPublicId(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markAllOwnNotificationsAsRead());
        assertThrows(AccessDeniedException.class,
                () -> notificationService.markAsRead(Long.MAX_VALUE));
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
