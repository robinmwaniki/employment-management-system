package com.ems.service.interfaces;

import com.ems.dto.response.NotificationResponse;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    /**
     * Creates a notification.
     *
     * @param employeeId the employee it is addressed to, or null for staff only
     */
    NotificationResponse create(
            Long employeeId,
            String title,
            String message);

    /** Staff view: every notification. */
    List<NotificationResponse> getLatestNotifications();

    long getUnreadCount();

    void markAsRead(Long id);

    void markAsReadByPublicId(UUID publicId);

    void markAllAsRead();

    /** Employee view: only the employee's own notifications. */
    List<NotificationResponse> getLatestNotificationsForEmployee(Long employeeId);

    long getUnreadCountForEmployee(Long employeeId);

    void markAsReadForEmployee(Long id, Long employeeId);

    void markAsReadForEmployeeByPublicId(UUID publicId, Long employeeId);

    void markAllAsReadForEmployee(Long employeeId);

    /** Principal-bound self-service operations; callers cannot supply another employee ID. */
    List<NotificationResponse> getOwnNotifications();
    long getOwnUnreadCount();
    void markOwnNotificationAsRead(Long id);
    void markOwnNotificationAsReadByPublicId(UUID publicId);
    void markAllOwnNotificationsAsRead();

}
