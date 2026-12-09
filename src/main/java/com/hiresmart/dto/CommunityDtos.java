package com.hiresmart.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class CommunityDtos {
    private CommunityDtos() {}

    public record CreatePostRequest(String content, String category) {}
    public record CreateCommentRequest(String content, Long parentCommentId) {}
    public record CreateReportRequest(String reason, String details) {}
    public record ModerateReportRequest(String action, String moderatorNote) {}

    public record PostResponse(
            Long id,
            String content,
            String category,
            String status,
            String mediaUrl,
            List<String> mediaUrls,
            Long authorId,
            String authorName,
            String authorRole,
            LocalDateTime createdAt,
            long likeCount,
            long commentCount,
            long saveCount,
            long shareCount,
            boolean likedByMe,
            boolean savedByMe,
            boolean authorFollowedByMe
    ) {}

    public record CommentResponse(
            Long id,
            Long postId,
            Long parentCommentId,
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

    public record FollowToggleResponse(
            Long targetUserId,
            boolean following,
            long followersCount
    ) {}

    public record PublicProfileResponse(
            Long userId,
            String fullName,
            String role,
            String headline,
            String organization,
            String location,
            List<String> skills,
            String about,
            long followersCount,
            long followingCount,
            boolean followedByMe,
            List<PostResponse> recentPosts
    ) {}
}
