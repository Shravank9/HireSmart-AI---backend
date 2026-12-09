package com.hiresmart.service;

import com.hiresmart.dto.NotificationDtos;
import com.hiresmart.entity.InAppNotification;
import com.hiresmart.entity.User;
import com.hiresmart.repository.InAppNotificationRepository;
import com.hiresmart.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class InAppNotificationService {
    private final InAppNotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public InAppNotificationService(InAppNotificationRepository notificationRepository,
                                    UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void createForUser(Long recipientId, String type, String title, String message, String targetPath) {
        User recipient = userRepository.findById(recipientId)
                .orElseThrow(() -> new IllegalArgumentException("Notification recipient was not found."));
        InAppNotification notification = new InAppNotification();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setTargetPath(targetPath);
        notificationRepository.save(notification);
    }

    @Transactional
    public void createForRole(String role, String type, String title, String message, String targetPath) {
        for (User recipient : userRepository.findByRole(role)) {
            InAppNotification notification = new InAppNotification();
            notification.setRecipient(recipient);
            notification.setType(type);
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setTargetPath(targetPath);
            notificationRepository.save(notification);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationDtos.NotificationResponse> getForUser(Long recipientId, int page, int size) {
        int boundedSize = Math.max(1, Math.min(size, 100));
        return notificationRepository.findByRecipient_IdOrderByCreatedAtDesc(
                        recipientId, PageRequest.of(Math.max(0, page), boundedSize, Sort.unsorted()))
                .map(this::toResponse)
                .getContent();
    }

    @Transactional(readOnly = true)
    public NotificationDtos.UnreadCountResponse getUnreadCount(Long recipientId) {
        return new NotificationDtos.UnreadCountResponse(
                notificationRepository.countByRecipient_IdAndReadAtIsNull(recipientId));
    }

    @Transactional
    public void markRead(Long notificationId, Long recipientId) {
        InAppNotification notification = notificationRepository.findByIdAndRecipient_Id(notificationId, recipientId)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found."));
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
    }

    @Transactional
    public NotificationDtos.MarkAllReadResponse markAllRead(Long recipientId) {
        return new NotificationDtos.MarkAllReadResponse(
                notificationRepository.markAllRead(recipientId, LocalDateTime.now()));
    }

    private NotificationDtos.NotificationResponse toResponse(InAppNotification notification) {
        return new NotificationDtos.NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getTargetPath(),
                notification.getReadAt() != null,
                notification.getCreatedAt()
        );
    }
}
