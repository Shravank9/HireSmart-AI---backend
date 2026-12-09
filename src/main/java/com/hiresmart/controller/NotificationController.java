package com.hiresmart.controller;

import com.hiresmart.dto.NotificationDtos;
import com.hiresmart.service.InAppNotificationService;
import io.jsonwebtoken.Claims;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("isAuthenticated()")
public class NotificationController {
    private final InAppNotificationService notificationService;

    public NotificationController(InAppNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationDtos.NotificationResponse>> getNotifications(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(notificationService.getForUser(userId(authentication), page, size));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<NotificationDtos.UnreadCountResponse> getUnreadCount(Authentication authentication) {
        return ResponseEntity.ok(notificationService.getUnreadCount(userId(authentication)));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@PathVariable Long id, Authentication authentication) {
        notificationService.markRead(id, userId(authentication));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/read-all")
    public ResponseEntity<NotificationDtos.MarkAllReadResponse> markAllRead(Authentication authentication) {
        return ResponseEntity.ok(notificationService.markAllRead(userId(authentication)));
    }

    private Long userId(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        return claims.get("userId", Long.class);
    }
}
