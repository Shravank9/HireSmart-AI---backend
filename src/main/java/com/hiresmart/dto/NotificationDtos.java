package com.hiresmart.dto;

import java.time.LocalDateTime;

public final class NotificationDtos {
    private NotificationDtos() {}

    public record NotificationResponse(
            Long id,
            String type,
            String title,
            String message,
            String targetPath,
            boolean read,
            LocalDateTime createdAt
    ) {}

    public record UnreadCountResponse(long count) {}

    public record MarkAllReadResponse(int updatedCount) {}
}
