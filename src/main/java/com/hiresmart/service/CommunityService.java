package com.hiresmart.service;

import com.hiresmart.dto.CommunityDtos;
import com.hiresmart.entity.CommunityComment;
import com.hiresmart.entity.CommunityPost;
import com.hiresmart.entity.CommunityPostLike;
import com.hiresmart.entity.CommunityPostReport;
import com.hiresmart.entity.User;
import com.hiresmart.repository.CommunityCommentRepository;
import com.hiresmart.repository.CommunityPostLikeRepository;
import com.hiresmart.repository.CommunityPostReportRepository;
import com.hiresmart.repository.CommunityPostRepository;
import com.hiresmart.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class CommunityService {
    private static final Set<String> CATEGORIES = Set.of("DISCUSSION", "CAREER_ADVICE", "INTERVIEW_TIPS", "JOB_SEARCH");
    private static final Set<String> REPORT_REASONS = Set.of("SPAM", "HARASSMENT", "MISINFORMATION", "OTHER");

    private final CommunityPostRepository postRepository;
    private final CommunityCommentRepository commentRepository;
    private final CommunityPostLikeRepository likeRepository;
    private final CommunityPostReportRepository reportRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService notificationService;
    private final CommunityMediaStorageService mediaStorageService;

    public CommunityService(CommunityPostRepository postRepository,
                            CommunityCommentRepository commentRepository,
                            CommunityPostLikeRepository likeRepository,
                            CommunityPostReportRepository reportRepository,
                            UserRepository userRepository,
                            InAppNotificationService notificationService,
                            CommunityMediaStorageService mediaStorageService) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.likeRepository = likeRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.mediaStorageService = mediaStorageService;
    }

    @Transactional(readOnly = true)
    public List<CommunityDtos.PostResponse> getPosts(Long userId, int page, int size, boolean admin) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 50));
        List<CommunityPost> posts = (admin
                ? postRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(boundedPage, boundedSize))
                : postRepository.findByStatusOrderByCreatedAtDesc("PUBLISHED", PageRequest.of(boundedPage, boundedSize)))
                .getContent();
        return toPostResponses(posts, userId);
    }

    @Transactional
    public CommunityDtos.PostResponse createPost(Long userId, CommunityDtos.CreatePostRequest request) throws IOException {
        return createPost(userId, request, null);
    }

    @Transactional
    public CommunityDtos.PostResponse createPost(Long userId, CommunityDtos.CreatePostRequest request,
                                                 MultipartFile media) throws IOException {
        String content = normalizeText(request.content(), 5000, "Post content");
        String category = normalizeChoice(request.category(), CATEGORIES, "Post category");
        User author = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        if (!"CANDIDATE".equals(author.getRole()) && !"RECRUITER".equals(author.getRole())) {
            throw new IllegalArgumentException("Only candidates and recruiters can publish community posts.");
        }

        CommunityPost post = new CommunityPost();
        post.setAuthor(author);
        post.setContent(content);
        post.setCategory(category);
        post.setStatus("PUBLISHED");
        post = postRepository.save(post);
        if (media != null && !media.isEmpty()) {
            CommunityMediaStorageService.UploadResult uploaded = mediaStorageService.uploadImage(media, post.getId());
            post.setMediaKey(uploaded.storageKey());
            post.setMediaContentType(uploaded.contentType());
            post = postRepository.save(post);
        }
        return toPostResponse(post, userId);
    }

    @Transactional
    public CommunityDtos.PostResponse updatePost(Long postId, Long userId, CommunityDtos.CreatePostRequest request) {
        CommunityPost post = getPost(postId);
        requireOwnerOrAdmin(post, userId, false);
        if (!"PUBLISHED".equals(post.getStatus())) {
            throw new IllegalArgumentException("Only published posts can be edited.");
        }
        post.setContent(normalizeText(request.content(), 5000, "Post content"));
        post.setCategory(normalizeChoice(request.category(), CATEGORIES, "Post category"));
        return toPostResponse(postRepository.save(post), userId);
    }

    @Transactional
    public void removePost(Long postId, Long userId, boolean admin) {
        CommunityPost post = getPost(postId);
        requireOwnerOrAdmin(post, userId, admin);
        post.setStatus("REMOVED");
        postRepository.save(post);
    }

    @Transactional
    public CommunityDtos.PostResponse toggleLike(Long postId, Long userId) {
        CommunityPost post = requirePublishedPost(postId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        var existing = likeRepository.findByPost_IdAndUser_Id(postId, userId);
        if (existing.isPresent()) {
            likeRepository.delete(existing.get());
        } else {
            CommunityPostLike like = new CommunityPostLike();
            like.setPost(post);
            like.setUser(user);
            likeRepository.save(like);
        }
        return toPostResponse(post, userId);
    }

    @Transactional(readOnly = true)
    public CommunityMediaStorageService.DownloadResult getMedia(Long postId, boolean admin) {
        CommunityPost post = getPost(postId);
        if (!"PUBLISHED".equals(post.getStatus()) && !admin) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND, "Community image was not found.");
        }
        return mediaStorageService.downloadImage(post.getMediaKey(), post.getMediaContentType());
    }

    @Transactional(readOnly = true)
    public List<CommunityDtos.CommentResponse> getComments(Long postId) {
        requirePublishedPost(postId);
        return commentRepository.findByPost_IdAndPost_StatusOrderByCreatedAtAsc(postId, "PUBLISHED").stream()
                .map(this::toCommentResponse)
                .toList();
    }

    @Transactional
    public CommunityDtos.CommentResponse addComment(Long postId, Long userId, CommunityDtos.CreateCommentRequest request) {
        CommunityPost post = requirePublishedPost(postId);
        User author = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        CommunityComment comment = new CommunityComment();
        comment.setPost(post);
        comment.setAuthor(author);
        comment.setContent(normalizeText(request.content(), 2000, "Comment"));
        comment = commentRepository.save(comment);

        if (!post.getAuthor().getId().equals(userId)) {
            notificationService.createForUser(post.getAuthor().getId(), "COMMUNITY_COMMENT",
                    "New comment on your post", author.getFullName() + " commented on your community post.", "/community");
        }
        return toCommentResponse(comment);
    }

    @Transactional
    public void reportPost(Long postId, Long userId, CommunityDtos.CreateReportRequest request) {
        CommunityPost post = requirePublishedPost(postId);
        if (post.getAuthor().getId().equals(userId)) {
            throw new IllegalArgumentException("You cannot report your own post.");
        }
        if (reportRepository.existsByPost_IdAndReporter_Id(postId, userId)) {
            throw new IllegalArgumentException("You have already reported this post.");
        }
        User reporter = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        CommunityPostReport report = new CommunityPostReport();
        report.setPost(post);
        report.setReporter(reporter);
        report.setReason(normalizeChoice(request.reason(), REPORT_REASONS, "Report reason"));
        report.setDetails(normalizeOptionalText(request.details(), 1000, "Report details"));
        reportRepository.save(report);
    }

    @Transactional(readOnly = true)
    public List<CommunityDtos.ReportResponse> getPendingReports(int page, int size) {
        int boundedSize = Math.max(1, Math.min(size, 50));
        return reportRepository.findByStatusOrderByCreatedAtDesc("PENDING",
                        PageRequest.of(Math.max(0, page), boundedSize))
                .getContent().stream()
                .map(this::toReportResponse)
                .toList();
    }

    @Transactional
    public void moderateReport(Long reportId, CommunityDtos.ModerateReportRequest request) {
        CommunityPostReport report = reportRepository.findByIdAndStatus(reportId, "PENDING")
                .orElseThrow(() -> new IllegalArgumentException("Pending report not found."));
        String action = request.action() == null ? "" : request.action().trim().toUpperCase(Locale.ROOT);
        if ("REMOVE_POST".equals(action)) {
            report.getPost().setStatus("REMOVED");
            postRepository.save(report.getPost());
            report.setStatus("ACTIONED");
        } else if ("DISMISS".equals(action)) {
            report.setStatus("DISMISSED");
        } else {
            throw new IllegalArgumentException("Moderation action must be REMOVE_POST or DISMISS.");
        }
        report.setModeratorNote(normalizeOptionalText(request.moderatorNote(), 1000, "Moderator note"));
        report.setResolvedAt(LocalDateTime.now());
        reportRepository.save(report);
    }

    private CommunityPost getPost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Community post not found."));
    }

    private CommunityPost requirePublishedPost(Long postId) {
        CommunityPost post = getPost(postId);
        if (!"PUBLISHED".equals(post.getStatus())) {
            throw new IllegalArgumentException("Community post is not available.");
        }
        return post;
    }

    private void requireOwnerOrAdmin(CommunityPost post, Long userId, boolean admin) {
        if (!admin && !post.getAuthor().getId().equals(userId)) {
            throw new org.springframework.security.access.AccessDeniedException("You cannot modify another user's post.");
        }
    }

    private List<CommunityDtos.PostResponse> toPostResponses(List<CommunityPost> posts, Long userId) {
        if (posts.isEmpty()) return List.of();
        List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
        Map<Long, Long> likeCounts = countsByPost(likeRepository.countByPostIds(postIds));
        Map<Long, Long> commentCounts = countsByPost(commentRepository.countByPostIds(postIds));
        Set<Long> likedPostIds = new HashSet<>(likeRepository.findLikedPostIds(userId, postIds));
        return posts.stream().map(post -> toPostResponse(post,
                likeCounts.getOrDefault(post.getId(), 0L),
                commentCounts.getOrDefault(post.getId(), 0L),
                likedPostIds.contains(post.getId()))).toList();
    }

    private CommunityDtos.PostResponse toPostResponse(CommunityPost post, Long userId) {
        return toPostResponse(post, likeRepository.countByPost_Id(post.getId()),
                commentRepository.countByPostIds(List.of(post.getId())).stream()
                        .mapToLong(row -> ((Number) row[1]).longValue()).sum(),
                likeRepository.existsByPost_IdAndUser_Id(post.getId(), userId));
    }

    private CommunityDtos.PostResponse toPostResponse(CommunityPost post, long likeCount, long commentCount, boolean likedByMe) {
        return new CommunityDtos.PostResponse(
                post.getId(), post.getContent(), post.getCategory(), post.getStatus(),
                post.getMediaKey() == null ? null : "/api/community/posts/" + post.getId() + "/media",
                post.getAuthor().getId(), post.getAuthor().getFullName(), post.getAuthor().getRole(),
                post.getCreatedAt(), likeCount, commentCount, likedByMe
        );
    }

    private CommunityDtos.CommentResponse toCommentResponse(CommunityComment comment) {
        return new CommunityDtos.CommentResponse(
                comment.getId(), comment.getPost().getId(), comment.getAuthor().getId(),
                comment.getAuthor().getFullName(), comment.getAuthor().getRole(),
                comment.getContent(), comment.getCreatedAt()
        );
    }

    private CommunityDtos.ReportResponse toReportResponse(CommunityPostReport report) {
        return new CommunityDtos.ReportResponse(
                report.getId(), report.getPost().getId(), report.getPost().getContent(),
                report.getPost().getStatus(), report.getReporter().getId(),
                report.getReporter().getFullName(), report.getReason(), report.getDetails(),
                report.getCreatedAt()
        );
    }

    private Map<Long, Long> countsByPost(List<Object[]> rows) {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            counts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private String normalizeText(String value, int maxLength, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(label + " must be no more than " + maxLength + " characters.");
        }
        return normalized;
    }

    private String normalizeOptionalText(String value, int maxLength, String label) {
        if (value == null || value.isBlank()) return null;
        return normalizeText(value, maxLength, label);
    }

    private String normalizeChoice(String value, Set<String> allowed, String label) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw new IllegalArgumentException("Choose a valid " + label.toLowerCase(Locale.ROOT) + ".");
        }
        return normalized;
    }
}
