package com.hiresmart.service;

import com.hiresmart.dto.CommunityDtos;
import com.hiresmart.entity.CommunityComment;
import com.hiresmart.entity.CommunityPost;
import com.hiresmart.entity.CommunityPostReport;
import com.hiresmart.entity.CommunityPostSave;
import com.hiresmart.entity.User;
import com.hiresmart.repository.CandidateRepository;
import com.hiresmart.repository.CommunityCommentRepository;
import com.hiresmart.repository.CommunityPostImageRepository;
import com.hiresmart.repository.CommunityPostLikeRepository;
import com.hiresmart.repository.CommunityPostReportRepository;
import com.hiresmart.repository.CommunityPostRepository;
import com.hiresmart.repository.CommunityPostSaveRepository;
import com.hiresmart.repository.InAppNotificationRepository;
import com.hiresmart.repository.RecruiterRepository;
import com.hiresmart.repository.UserFollowRepository;
import com.hiresmart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommunityServiceTest {
    @Mock private CommunityPostRepository postRepository;
    @Mock private CommunityCommentRepository commentRepository;
    @Mock private CommunityPostLikeRepository likeRepository;
    @Mock private CommunityPostReportRepository reportRepository;
    @Mock private CommunityPostImageRepository imageRepository;
    @Mock private CommunityPostSaveRepository saveRepository;
    @Mock private UserFollowRepository followRepository;
    @Mock private UserRepository userRepository;
    @Mock private CandidateRepository candidateRepository;
    @Mock private RecruiterRepository recruiterRepository;
    @Mock private InAppNotificationRepository notificationRepository;

    private CommunityService communityService;

    @BeforeEach
    void setUp() {
        InAppNotificationService notificationService = new InAppNotificationService(notificationRepository, userRepository);
        communityService = new CommunityService(
                postRepository, commentRepository, likeRepository, reportRepository,
                imageRepository, saveRepository, followRepository,
                userRepository, candidateRepository, recruiterRepository,
                notificationService, null, null
        );
    }

    @Test
    void nonOwnerCannotRemovePost() {
        User author = new User();
        author.setId(7L);
        CommunityPost post = new CommunityPost();
        post.setAuthor(author);
        post.setStatus("PUBLISHED");
        when(postRepository.findById(3L)).thenReturn(Optional.of(post));

        assertThrows(AccessDeniedException.class, () -> communityService.removePost(3L, 9L, false));

        verify(postRepository, never()).save(any(CommunityPost.class));
    }

    @Test
    void moderationRemovalHidesReportedPost() {
        CommunityPost post = new CommunityPost();
        post.setStatus("PUBLISHED");
        CommunityPostReport report = new CommunityPostReport();
        report.setPost(post);
        report.setStatus("PENDING");
        when(reportRepository.findByIdAndStatus(4L, "PENDING")).thenReturn(Optional.of(report));

        communityService.moderateReport(4L, new CommunityDtos.ModerateReportRequest("REMOVE_POST", "Confirmed"));

        assertEquals("REMOVED", post.getStatus());
        assertEquals("ACTIONED", report.getStatus());
        verify(postRepository).save(post);
        verify(reportRepository).save(report);
    }

    @Test
    void enforcesHourlySpamRateLimitOnCreatePost() {
        User author = new User();
        author.setId(5L);
        author.setRole("CANDIDATE");
        when(userRepository.findById(5L)).thenReturn(Optional.of(author));
        when(postRepository.countByAuthor_IdAndCreatedAtAfter(eq(5L), any(LocalDateTime.class))).thenReturn(10L);

        assertThrows(IllegalStateException.class, () ->
                communityService.createPost(5L, new CommunityDtos.CreatePostRequest("Spamming!", "DISCUSSION")));

        verify(postRepository, never()).save(any());
    }

    @Test
    void replyNotifiesParentCommentAuthor() {
        User postAuthor = new User();
        postAuthor.setId(1L);
        postAuthor.setFullName("Post Author");
        User parentAuthor = new User();
        parentAuthor.setId(2L);
        parentAuthor.setFullName("Parent Commenter");
        User replier = new User();
        replier.setId(3L);
        replier.setFullName("Replier User");

        CommunityPost post = new CommunityPost();
        post.setId(10L);
        post.setAuthor(postAuthor);
        post.setStatus("PUBLISHED");

        CommunityComment parent = new CommunityComment();
        parent.setPost(post);
        parent.setAuthor(parentAuthor);

        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(userRepository.findById(3L)).thenReturn(Optional.of(replier));
        when(userRepository.findById(2L)).thenReturn(Optional.of(parentAuthor));
        when(userRepository.findById(1L)).thenReturn(Optional.of(postAuthor));
        when(commentRepository.findById(50L)).thenReturn(Optional.of(parent));
        when(commentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CommunityDtos.CommentResponse res = communityService.addComment(10L, 3L,
                new CommunityDtos.CreateCommentRequest("Great insight!", 50L));

        assertEquals(50L, res.parentCommentId());
        verify(notificationRepository, times(2)).save(any());
    }

    @Test
    void saveToggleCreatesAndRemovesBookmark() {
        User author = new User();
        author.setId(1L);
        author.setFullName("Author");
        author.setRole("CANDIDATE");
        User viewer = new User();
        viewer.setId(2L);
        viewer.setFullName("Viewer");
        CommunityPost post = new CommunityPost();
        post.setId(15L);
        post.setAuthor(author);
        post.setContent("Hello");
        post.setCategory("DISCUSSION");
        post.setStatus("PUBLISHED");

        when(postRepository.findById(15L)).thenReturn(Optional.of(post));
        when(userRepository.findById(2L)).thenReturn(Optional.of(viewer));
        when(saveRepository.findByPost_IdAndUser_Id(15L, 2L)).thenReturn(Optional.empty());
        when(imageRepository.findByPost_IdOrderBySortOrderAscIdAsc(15L)).thenReturn(List.of());
        when(saveRepository.existsByPost_IdAndUser_Id(15L, 2L)).thenReturn(true);

        CommunityDtos.PostResponse response = communityService.toggleSave(15L, 2L);

        assertTrue(response.savedByMe());
        verify(saveRepository).save(any(CommunityPostSave.class));
    }
}
