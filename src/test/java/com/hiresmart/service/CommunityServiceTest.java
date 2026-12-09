package com.hiresmart.service;

import com.hiresmart.dto.CommunityDtos;
import com.hiresmart.entity.CommunityPost;
import com.hiresmart.entity.CommunityPostReport;
import com.hiresmart.entity.User;
import com.hiresmart.repository.CommunityCommentRepository;
import com.hiresmart.repository.CommunityPostLikeRepository;
import com.hiresmart.repository.CommunityPostReportRepository;
import com.hiresmart.repository.CommunityPostRepository;
import com.hiresmart.repository.InAppNotificationRepository;
import com.hiresmart.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommunityServiceTest {
    @Mock private CommunityPostRepository postRepository;
    @Mock private CommunityCommentRepository commentRepository;
    @Mock private CommunityPostLikeRepository likeRepository;
    @Mock private CommunityPostReportRepository reportRepository;
    @Mock private UserRepository userRepository;
    @Mock private InAppNotificationRepository notificationRepository;
    private CommunityService communityService;

    @BeforeEach
    void setUp() {
        InAppNotificationService notificationService = new InAppNotificationService(notificationRepository, userRepository);
        communityService = new CommunityService(postRepository, commentRepository, likeRepository, reportRepository,
                userRepository, notificationService, null);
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
}
