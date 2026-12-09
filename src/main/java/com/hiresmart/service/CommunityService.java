package com.hiresmart.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.CommunityDtos;
import com.hiresmart.entity.Candidate;
import com.hiresmart.entity.CommunityComment;
import com.hiresmart.entity.CommunityPost;
import com.hiresmart.entity.CommunityPostImage;
import com.hiresmart.entity.CommunityPostLike;
import com.hiresmart.entity.CommunityPostReport;
import com.hiresmart.entity.CommunityPostSave;
import com.hiresmart.entity.Recruiter;
import com.hiresmart.entity.User;
import com.hiresmart.entity.UserFollow;
import com.hiresmart.repository.CandidateRepository;
import com.hiresmart.repository.CommunityCommentRepository;
import com.hiresmart.repository.CommunityPostImageRepository;
import com.hiresmart.repository.CommunityPostLikeRepository;
import com.hiresmart.repository.CommunityPostReportRepository;
import com.hiresmart.repository.CommunityPostRepository;
import com.hiresmart.repository.CommunityPostSaveRepository;
import com.hiresmart.repository.RecruiterRepository;
import com.hiresmart.repository.UserFollowRepository;
import com.hiresmart.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CommunityService {
    private static final int MAX_POSTS_PER_HOUR = 10;
    private static final int MAX_IMAGES_PER_POST = 4;
    private static final Set<String> CATEGORIES = Set.of(
            "DISCUSSION", "CAREER_ADVICE", "INTERVIEW_TIPS", "JOB_SEARCH",
            "PROJECT_SHOWCASE", "PLACEMENT_EXPERIENCE", "CAREER_UPDATE", "INTERNSHIP_EXPERIENCE"
    );
    private static final Set<String> REPORT_REASONS = Set.of("SPAM", "HARASSMENT", "MISINFORMATION", "OTHER");

    private final CommunityPostRepository postRepository;
    private final CommunityCommentRepository commentRepository;
    private final CommunityPostLikeRepository likeRepository;
    private final CommunityPostReportRepository reportRepository;
    private final CommunityPostImageRepository imageRepository;
    private final CommunityPostSaveRepository saveRepository;
    private final UserFollowRepository followRepository;
    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final RecruiterRepository recruiterRepository;
    private final InAppNotificationService notificationService;
    private final CommunityMediaStorageService mediaStorageService;
    @Nullable
    private final EmailNotificationService emailNotificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public CommunityService(CommunityPostRepository postRepository,
                            CommunityCommentRepository commentRepository,
                            CommunityPostLikeRepository likeRepository,
                            CommunityPostReportRepository reportRepository,
                            CommunityPostImageRepository imageRepository,
                            CommunityPostSaveRepository saveRepository,
                            UserFollowRepository followRepository,
                            UserRepository userRepository,
                            CandidateRepository candidateRepository,
                            RecruiterRepository recruiterRepository,
                            InAppNotificationService notificationService,
                            CommunityMediaStorageService mediaStorageService,
                            @Autowired(required = false) @Nullable EmailNotificationService emailNotificationService) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.likeRepository = likeRepository;
        this.reportRepository = reportRepository;
        this.imageRepository = imageRepository;
        this.saveRepository = saveRepository;
        this.followRepository = followRepository;
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.recruiterRepository = recruiterRepository;
        this.notificationService = notificationService;
        this.mediaStorageService = mediaStorageService;
        this.emailNotificationService = emailNotificationService;
    }

    @Transactional(readOnly = true)
    public List<CommunityDtos.PostResponse> getPosts(@Nullable Long userId, int page, int size, boolean admin, String feed) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 50));
        String normalizedFeed = feed == null ? "LATEST" : feed.trim().toUpperCase(Locale.ROOT);

        List<CommunityPost> posts;
        if ("FOLLOWING".equals(normalizedFeed)) {
            if (userId == null) return List.of();
            List<Long> followingIds = followRepository.findFollowingIds(userId);
            if (followingIds.isEmpty()) return List.of();
            posts = postRepository.findByStatusAndAuthor_IdInOrderByCreatedAtDesc(
                    "PUBLISHED", followingIds, PageRequest.of(boundedPage, boundedSize)).getContent();
        } else if ("SAVED".equals(normalizedFeed)) {
            if (userId == null) return List.of();
            List<Long> savedIds = saveRepository.findAllSavedPostIdsByUser(userId);
            if (savedIds.isEmpty()) return List.of();
            posts = postRepository.findByStatusAndIdInOrderByCreatedAtDesc(
                    "PUBLISHED", savedIds, PageRequest.of(boundedPage, boundedSize)).getContent();
        } else if ("TRENDING".equals(normalizedFeed)) {
            List<CommunityPost> recent = postRepository.findByStatusOrderByCreatedAtDesc(
                    "PUBLISHED", PageRequest.of(0, 50)).getContent();
            List<CommunityDtos.PostResponse> responses = toPostResponses(recent, userId);
            return responses.stream()
                    .sorted(Comparator.comparingLong((CommunityDtos.PostResponse p) ->
                            p.likeCount() + (p.commentCount() * 2L) + p.shareCount() + p.saveCount()).reversed()
                            .thenComparing(CommunityDtos.PostResponse::createdAt, Comparator.reverseOrder()))
                    .skip((long) boundedPage * boundedSize)
                    .limit(boundedSize)
                    .toList();
        } else {
            posts = (admin
                    ? postRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(boundedPage, boundedSize))
                    : postRepository.findByStatusOrderByCreatedAtDesc("PUBLISHED", PageRequest.of(boundedPage, boundedSize)))
                    .getContent();
        }
        return toPostResponses(posts, userId);
    }

    @Transactional
    public CommunityDtos.PostResponse createPost(Long userId, CommunityDtos.CreatePostRequest request) throws IOException {
        return createPost(userId, request, List.of());
    }

    @Transactional
    public CommunityDtos.PostResponse createPost(Long userId, CommunityDtos.CreatePostRequest request,
                                                 @Nullable List<MultipartFile> mediaFiles) throws IOException {
        String content = normalizeText(request.content(), 5000, "Post content");
        String category = normalizeChoice(request.category(), CATEGORIES, "Post category");
        User author = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        if (!"CANDIDATE".equals(author.getRole()) && !"RECRUITER".equals(author.getRole())) {
            throw new IllegalArgumentException("Only candidates and recruiters can publish community posts.");
        }

        long recentPosts = postRepository.countByAuthor_IdAndCreatedAtAfter(userId, LocalDateTime.now().minusHours(1));
        if (recentPosts >= MAX_POSTS_PER_HOUR) {
            throw new IllegalStateException("Posting limit reached (max " + MAX_POSTS_PER_HOUR + " posts/hour). Please try again shortly.");
        }

        List<MultipartFile> nonEmptyFiles = mediaFiles == null ? List.of() :
                mediaFiles.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (nonEmptyFiles.size() > MAX_IMAGES_PER_POST) {
            throw new IllegalArgumentException("You can attach up to " + MAX_IMAGES_PER_POST + " images per post.");
        }

        CommunityPost post = new CommunityPost();
        post.setAuthor(author);
        post.setContent(content);
        post.setCategory(category);
        post.setStatus("PUBLISHED");
        post = postRepository.save(post);

        for (int i = 0; i < nonEmptyFiles.size(); i++) {
            MultipartFile file = nonEmptyFiles.get(i);
            CommunityMediaStorageService.UploadResult uploaded = mediaStorageService.uploadImage(file, post.getId());
            if (i == 0) {
                post.setMediaKey(uploaded.storageKey());
                post.setMediaContentType(uploaded.contentType());
                post = postRepository.save(post);
            }
            CommunityPostImage img = new CommunityPostImage();
            img.setPost(post);
            img.setStorageKey(uploaded.storageKey());
            img.setContentType(uploaded.contentType());
            img.setSortOrder(i);
            imageRepository.save(img);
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
            if (!post.getAuthor().getId().equals(userId)) {
                notificationService.createForUser(post.getAuthor().getId(), "COMMUNITY_LIKE",
                        "New reaction on your post",
                        user.getFullName() + " liked your community post.", "/community");
            }
        }
        return toPostResponse(post, userId);
    }

    @Transactional
    public CommunityDtos.PostResponse toggleSave(Long postId, Long userId) {
        CommunityPost post = requirePublishedPost(postId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        var existing = saveRepository.findByPost_IdAndUser_Id(postId, userId);
        if (existing.isPresent()) {
            saveRepository.delete(existing.get());
        } else {
            CommunityPostSave save = new CommunityPostSave();
            save.setPost(post);
            save.setUser(user);
            saveRepository.save(save);
        }
        return toPostResponse(post, userId);
    }

    @Transactional
    public CommunityDtos.PostResponse recordShare(Long postId, @Nullable Long userId) {
        CommunityPost post = requirePublishedPost(postId);
        post.setShareCount(post.getShareCount() + 1);
        post = postRepository.save(post);
        return toPostResponse(post, userId);
    }

    @Transactional(readOnly = true)
    public CommunityMediaStorageService.DownloadResult getMedia(Long postId, @Nullable Long imageId, boolean admin) {
        CommunityPost post = getPost(postId);
        if (!"PUBLISHED".equals(post.getStatus()) && !admin) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Community image was not found.");
        }
        if (imageId != null) {
            CommunityPostImage image = imageRepository.findByIdAndPost_Id(imageId, postId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Community image was not found."));
            return mediaStorageService.downloadImage(image.getStorageKey(), image.getContentType());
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
        Long parentCommentId = request.parentCommentId();
        CommunityComment parentComment = null;
        if (parentCommentId != null) {
            parentComment = commentRepository.findById(parentCommentId)
                    .orElseThrow(() -> new IllegalArgumentException("Parent comment not found."));
            if (!parentComment.getPost().getId().equals(postId)) {
                throw new IllegalArgumentException("Reply must reference a comment on the same post.");
            }
        }

        CommunityComment comment = new CommunityComment();
        comment.setPost(post);
        comment.setAuthor(author);
        comment.setParentCommentId(parentCommentId);
        comment.setContent(normalizeText(request.content(), 2000, "Comment"));
        comment = commentRepository.save(comment);

        if (parentComment != null && !parentComment.getAuthor().getId().equals(userId)) {
            User parentAuthor = parentComment.getAuthor();
            notificationService.createForUser(parentAuthor.getId(), "COMMUNITY_REPLY",
                    "New reply to your comment",
                    author.getFullName() + " replied to your comment.", "/community");
            if (emailNotificationService != null) {
                try {
                    emailNotificationService.sendCommunityInteractionNotification(
                            parentAuthor.getEmail(), parentAuthor.getFullName(),
                            "New reply on HireSmart Community",
                            author.getFullName() + " replied to your comment.");
                } catch (Exception ignored) {}
            }
        }

        if (!post.getAuthor().getId().equals(userId)
                && (parentComment == null || !parentComment.getAuthor().getId().equals(post.getAuthor().getId()))) {
            notificationService.createForUser(post.getAuthor().getId(), "COMMUNITY_COMMENT",
                    "New comment on your post", author.getFullName() + " commented on your community post.", "/community");
            if (emailNotificationService != null) {
                try {
                    emailNotificationService.sendCommunityInteractionNotification(
                            post.getAuthor().getEmail(), post.getAuthor().getFullName(),
                            "New comment on HireSmart Community",
                            author.getFullName() + " commented on your community post.");
                } catch (Exception ignored) {}
            }
        }
        return toCommentResponse(comment);
    }

    @Transactional
    public CommunityDtos.FollowToggleResponse toggleFollow(Long followerId, Long targetUserId) {
        if (followerId.equals(targetUserId)) {
            throw new IllegalArgumentException("You cannot follow your own profile.");
        }
        User follower = userRepository.findById(followerId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated account was not found."));
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        var existing = followRepository.findByFollower_IdAndFollowing_Id(followerId, targetUserId);
        boolean nowFollowing;
        if (existing.isPresent()) {
            followRepository.delete(existing.get());
            nowFollowing = false;
        } else {
            UserFollow follow = new UserFollow();
            follow.setFollower(follower);
            follow.setFollowing(target);
            followRepository.save(follow);
            nowFollowing = true;
            notificationService.createForUser(targetUserId, "COMMUNITY_FOLLOW",
                    "New follower", follower.getFullName() + " started following your community updates.", "/community");
        }
        long followersCount = followRepository.countByFollowing_Id(targetUserId);
        return new CommunityDtos.FollowToggleResponse(targetUserId, nowFollowing, followersCount);
    }

    @Transactional(readOnly = true)
    public CommunityDtos.PublicProfileResponse getPublicProfile(Long targetUserId, @Nullable Long viewerId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("User profile not found."));

        String headline = "HireSmart Community Member";
        String organization = "";
        String location = "";
        List<String> skills = List.of();
        String about = "";

        if ("CANDIDATE".equals(target.getRole())) {
            Optional<Candidate> candOpt = candidateRepository.findByUserId(targetUserId);
            if (candOpt.isPresent()) {
                Candidate c = candOpt.get();
                headline = c.getTitle() != null && !c.getTitle().isBlank() ? c.getTitle() : "Job Seeker";
                location = c.getLocation() != null ? c.getLocation() : "";
                about = c.getBio() != null ? c.getBio() : "";
                skills = parseStringList(c.getSkillsJson());
                List<Map<String, Object>> eduList = parseMapList(c.getEducationJson());
                if (!eduList.isEmpty() && eduList.get(0).get("college") != null) {
                    organization = String.valueOf(eduList.get(0).get("college"));
                }
            }
        } else if ("RECRUITER".equals(target.getRole())) {
            Optional<Recruiter> recOpt = recruiterRepository.findByUserId(targetUserId);
            if (recOpt.isPresent()) {
                Recruiter r = recOpt.get();
                headline = r.getTitle() != null && !r.getTitle().isBlank() ? r.getTitle() : "Recruiter";
                if (r.getCompany() != null) {
                    organization = r.getCompany().getName() != null ? r.getCompany().getName() : "";
                    location = r.getCompany().getLocation() != null ? r.getCompany().getLocation() : "";
                    about = r.getCompany().getDescription() != null ? r.getCompany().getDescription() : "";
                }
            }
        } else if ("ADMIN".equals(target.getRole())) {
            headline = "Platform Administrator";
        }

        long followers = followRepository.countByFollowing_Id(targetUserId);
        long following = followRepository.countByFollower_Id(targetUserId);
        boolean followedByMe = viewerId != null && !viewerId.equals(targetUserId)
                && followRepository.existsByFollower_IdAndFollowing_Id(viewerId, targetUserId);

        List<CommunityPost> recent = postRepository.findTop10ByStatusAndAuthor_IdOrderByCreatedAtDesc("PUBLISHED", targetUserId);
        List<CommunityDtos.PostResponse> postResponses = toPostResponses(recent, viewerId);

        return new CommunityDtos.PublicProfileResponse(
                target.getId(), target.getFullName(), target.getRole(),
                headline, organization, location, skills, about,
                followers, following, followedByMe, postResponses
        );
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

        notificationService.createForRole("ADMIN", "COMMUNITY_REPORT",
                "Reported community post",
                reporter.getFullName() + " reported a post for " + report.getReason() + ".",
                "/community");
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
            throw new AccessDeniedException("You cannot modify another user's post.");
        }
    }

    private List<CommunityDtos.PostResponse> toPostResponses(List<CommunityPost> posts, @Nullable Long userId) {
        if (posts.isEmpty()) return List.of();
        List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
        Map<Long, Long> likeCounts = countsByPost(likeRepository.countByPostIds(postIds));
        Map<Long, Long> commentCounts = countsByPost(commentRepository.countByPostIds(postIds));
        Map<Long, Long> saveCounts = countsByPost(saveRepository.countByPostIds(postIds));
        Set<Long> likedPostIds = userId == null ? Set.of() : new HashSet<>(likeRepository.findLikedPostIds(userId, postIds));
        Set<Long> savedPostIds = userId == null ? Set.of() : new HashSet<>(saveRepository.findSavedPostIds(userId, postIds));
        Set<Long> followingIds = userId == null ? Set.of() : new HashSet<>(followRepository.findFollowingIds(userId));

        Map<Long, List<String>> imagesByPost = new HashMap<>();
        for (CommunityPostImage img : imageRepository.findByPost_IdInOrderBySortOrderAscIdAsc(postIds)) {
            imagesByPost.computeIfAbsent(img.getPost().getId(), k -> new ArrayList<>())
                    .add("/api/community/posts/" + img.getPost().getId() + "/media/" + img.getId());
        }

        return posts.stream().map(post -> {
            List<String> urls = imagesByPost.getOrDefault(post.getId(),
                    post.getMediaKey() == null ? List.of() : List.of("/api/community/posts/" + post.getId() + "/media"));
            return toPostResponse(post,
                    urls,
                    likeCounts.getOrDefault(post.getId(), 0L),
                    commentCounts.getOrDefault(post.getId(), 0L),
                    saveCounts.getOrDefault(post.getId(), 0L),
                    likedPostIds.contains(post.getId()),
                    savedPostIds.contains(post.getId()),
                    followingIds.contains(post.getAuthor().getId()));
        }).toList();
    }

    private CommunityDtos.PostResponse toPostResponse(CommunityPost post, @Nullable Long userId) {
        List<CommunityPostImage> imgs = imageRepository.findByPost_IdOrderBySortOrderAscIdAsc(post.getId());
        List<String> urls = imgs.isEmpty()
                ? (post.getMediaKey() == null ? List.of() : List.of("/api/community/posts/" + post.getId() + "/media"))
                : imgs.stream().map(img -> "/api/community/posts/" + post.getId() + "/media/" + img.getId()).toList();
        boolean followed = userId != null && followRepository.existsByFollower_IdAndFollowing_Id(userId, post.getAuthor().getId());
        return toPostResponse(post,
                urls,
                likeRepository.countByPost_Id(post.getId()),
                commentRepository.countByPostIds(List.of(post.getId())).stream()
                        .mapToLong(row -> ((Number) row[1]).longValue()).sum(),
                saveRepository.countByPost_Id(post.getId()),
                userId != null && likeRepository.existsByPost_IdAndUser_Id(post.getId(), userId),
                userId != null && saveRepository.existsByPost_IdAndUser_Id(post.getId(), userId),
                followed);
    }

    private CommunityDtos.PostResponse toPostResponse(CommunityPost post, List<String> mediaUrls,
                                                      long likeCount, long commentCount, long saveCount,
                                                      boolean likedByMe, boolean savedByMe, boolean authorFollowedByMe) {
        String primaryMedia = !mediaUrls.isEmpty()
                ? mediaUrls.get(0)
                : (post.getMediaKey() == null ? null : "/api/community/posts/" + post.getId() + "/media");
        return new CommunityDtos.PostResponse(
                post.getId(), post.getContent(), post.getCategory(), post.getStatus(),
                primaryMedia, mediaUrls,
                post.getAuthor().getId(), post.getAuthor().getFullName(), post.getAuthor().getRole(),
                post.getCreatedAt(), likeCount, commentCount, saveCount, post.getShareCount(),
                likedByMe, savedByMe, authorFollowedByMe
        );
    }

    private CommunityDtos.CommentResponse toCommentResponse(CommunityComment comment) {
        return new CommunityDtos.CommentResponse(
                comment.getId(), comment.getPost().getId(), comment.getParentCommentId(),
                comment.getAuthor().getId(), comment.getAuthor().getFullName(), comment.getAuthor().getRole(),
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

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<Map<String, Object>> parseMapList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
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
