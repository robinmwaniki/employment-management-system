package com.ems.notification.service;

import com.ems.dto.response.NotificationResponse;
import com.ems.entity.Employee;
import com.ems.entity.Notification;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.NotificationMapper;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.NotificationRepository;
import com.ems.repository.UserRepository;
import com.ems.entity.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ems.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;

    @Override
    public NotificationResponse create(
            Long employeeId,
            String title,
            String message) {

        Employee employee = employeeId == null
                ? null
                : employeeRepository.getReferenceById(employeeId);

        Notification notification = Notification.builder()
                .employee(employee)
                .title(title)
                .message(message)
                .isRead(false)
                .build();

        return NotificationMapper.toResponse(
                notificationRepository.save(notification));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('notification.read')")
    public List<NotificationResponse> getLatestNotifications() {

        return notificationRepository
                .findTop10ByOrderByCreatedAtDesc()
                .stream()
                .map(NotificationMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('notification.read')")
    public long getUnreadCount() {

        return notificationRepository.countByIsReadFalse();
    }

    @Override
    @PreAuthorize("hasAuthority('notification.manage')")
    public void markAsRead(Long id) {

        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Notification not found"));

        notification.setRead(true);
    }

    @Override
    @PreAuthorize("hasAuthority('notification.manage')")
    public void markAsReadByPublicId(UUID publicId) {
        Notification notification = notificationRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.setRead(true);
    }

    @Override
    @PreAuthorize("hasAuthority('notification.manage')")
    public void markAllAsRead() {

        notificationRepository.markAllAsRead();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('notification.self.read')")
    public List<NotificationResponse> getLatestNotificationsForEmployee(
            Long employeeId) {

        return notificationRepository
                .findTop10ByEmployeeIdOrderByCreatedAtDesc(currentEmployeeId())
                .stream()
                .map(NotificationMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('notification.self.read')")
    public long getUnreadCountForEmployee(Long employeeId) {

        return notificationRepository
                .countByEmployeeIdAndIsReadFalse(currentEmployeeId());
    }

    /**
     * An employee can only mark their own notifications; anyone else's is
     * reported as not found.
     */
    @Override
    @PreAuthorize("hasAuthority('notification.self.manage')")
    public void markAsReadForEmployee(Long id, Long employeeId) {

        Notification notification = notificationRepository
                .findByIdAndEmployeeId(id, currentEmployeeId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Notification not found"));

        notification.setRead(true);
    }

    @Override
    @PreAuthorize("hasAuthority('notification.self.manage')")
    public void markAsReadForEmployeeByPublicId(UUID publicId, Long employeeId) {
        Notification notification = notificationRepository.findByPublicIdAndEmployeeId(publicId, currentEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.setRead(true);
    }

    @Override
    @PreAuthorize("hasAuthority('notification.self.manage')")
    public void markAllAsReadForEmployee(Long employeeId) {

        notificationRepository.markAllAsReadForEmployee(currentEmployeeId());
    }
    /**
     * Self-service notification ownership is always derived from the authenticated
     * account. The employeeId parameters remain temporarily for API compatibility
     * with existing callers, but are deliberately never trusted.
     */
    private Long currentEmployeeId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getEmployee() == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        return user.getEmployee().getId();
    }

}
