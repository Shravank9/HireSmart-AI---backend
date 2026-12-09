package com.hiresmart.dto;

import java.time.LocalDateTime;

public final class CommunityDtos {
    private CommunityDtos() {}

    public record CreatePostRequest(String content, String category) {}
    public record CreateCommentRequest(String content) {}
    public record CreateReportRequest(String reason, String details) {}
    public record ModerateReportRequest(String action, String moderatorNote) {}

    public record PostResponse(
            Long id,
            String content,
            String category,
            String status,
            String mediaUrl,
            Long authorId,
            String authorName,
            String authorRole,
            LocalDateTime createdAt,
            long likeCount,
            long commentCount,
            boolean likedByMe
    ) {}

    public record CommentResponse(
            Long id,
            Long postId,
            Long authorId,
            String authorName,
            String authorRole,
            String content,
            LocalDateTime createdAt
    ) {}

    public record ReportResponse(
            Long id,
            Long postId,
            String postContent,
            String postStatus,
            Long reporterId,
            String reporterName,
            String reason,
            String details,
            LocalDateTime createdAt
    ) {}
}
