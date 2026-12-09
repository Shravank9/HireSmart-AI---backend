package com.hiresmart.controller;

import com.hiresmart.dto.CommunityDtos;
import com.hiresmart.service.CommunityMediaStorageService;
import com.hiresmart.service.CommunityService;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/community")
@PreAuthorize("isAuthenticated()")
public class CommunityController {
    private final CommunityService communityService;

    public CommunityController(CommunityService communityService) {
        this.communityService = communityService;
    }

    @GetMapping("/posts")
    public ResponseEntity<List<CommunityDtos.PostResponse>> getPosts(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(communityService.getPosts(userId(authentication), page, size, isAdmin(authentication)));
    }

    @PostMapping(value = "/posts", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    public ResponseEntity<CommunityDtos.PostResponse> createPost(
            @RequestBody CommunityDtos.CreatePostRequest request, Authentication authentication) throws IOException {
        return ResponseEntity.ok(communityService.createPost(userId(authentication), request));
    }

    @PostMapping(value = "/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    public ResponseEntity<CommunityDtos.PostResponse> createPostWithMedia(
            @RequestParam String content,
            @RequestParam String category,
            @RequestParam MultipartFile media,
            Authentication authentication) throws IOException {
        return ResponseEntity.ok(communityService.createPost(userId(authentication),
                new CommunityDtos.CreatePostRequest(content, category), media));
    }

    @PutMapping("/posts/{postId}")
    public ResponseEntity<CommunityDtos.PostResponse> updatePost(
            @PathVariable Long postId,
            @RequestBody CommunityDtos.CreatePostRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(communityService.updatePost(postId, userId(authentication), request));
    }

    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> removePost(@PathVariable Long postId, Authentication authentication) {
        communityService.removePost(postId, userId(authentication), isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/posts/{postId}/like")
    public ResponseEntity<CommunityDtos.PostResponse> toggleLike(
            @PathVariable Long postId, Authentication authentication) {
        return ResponseEntity.ok(communityService.toggleLike(postId, userId(authentication)));
    }

    @GetMapping("/posts/{postId}/media")
    public ResponseEntity<byte[]> getMedia(@PathVariable Long postId, Authentication authentication) {
        CommunityMediaStorageService.DownloadResult media = communityService.getMedia(postId, isAdmin(authentication));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .body(media.content());
    }

    @GetMapping("/posts/{postId}/comments")
    public ResponseEntity<List<CommunityDtos.CommentResponse>> getComments(@PathVariable Long postId) {
        return ResponseEntity.ok(communityService.getComments(postId));
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommunityDtos.CommentResponse> addComment(
            @PathVariable Long postId,
            @RequestBody CommunityDtos.CreateCommentRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(communityService.addComment(postId, userId(authentication), request));
    }

    @PostMapping("/posts/{postId}/reports")
    public ResponseEntity<Void> reportPost(
            @PathVariable Long postId,
            @RequestBody CommunityDtos.CreateReportRequest request,
            Authentication authentication) {
        communityService.reportPost(postId, userId(authentication), request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/reports")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CommunityDtos.ReportResponse>> getPendingReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(communityService.getPendingReports(page, size));
    }

    @PutMapping("/admin/reports/{reportId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> moderateReport(
            @PathVariable Long reportId,
            @RequestBody CommunityDtos.ModerateReportRequest request) {
        communityService.moderateReport(reportId, request);
        return ResponseEntity.noContent().build();
    }

    private Long userId(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        return claims.get("userId", Long.class);
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
