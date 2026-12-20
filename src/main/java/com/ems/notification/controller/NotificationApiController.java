package com.ems.notification.controller;

import com.ems.dto.response.NotificationResponse;
import com.ems.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationApiController {

    private final NotificationService notificationService;

    @GetMapping
    @PreAuthorize("hasAuthority('notification.read')")
    public List<NotificationResponse> getAll() {

        return notificationService.getLatestNotifications();
    }

    @PostMapping("/public/{publicId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('notification.manage')")
    public void markReadByPublicId(@PathVariable UUID publicId) {
        notificationService.markAsReadByPublicId(publicId);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('notification.manage')")
    public void markRead(@PathVariable Long id) {

        notificationService.markAsRead(id);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('notification.manage')")
    public void markAllRead() {

        notificationService.markAllAsRead();
    }
}
