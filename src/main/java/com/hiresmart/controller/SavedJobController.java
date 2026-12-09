package com.hiresmart.controller;

import com.hiresmart.dto.JobDtos;
import com.hiresmart.service.JobService;
import io.jsonwebtoken.Claims;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/saved-jobs")
@PreAuthorize("hasRole('CANDIDATE')")
public class SavedJobController {

    private final JobService jobService;

    public SavedJobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<List<JobDtos.JobResponse>> getSavedJobs(Authentication authentication) {
        return ResponseEntity.ok(jobService.getSavedJobs(userId(authentication)));
    }

    @PostMapping("/{jobId}")
    public ResponseEntity<Map<String, String>> saveJob(@PathVariable Long jobId, Authentication authentication) {
        jobService.saveJob(jobId, userId(authentication));
        return ResponseEntity.ok(Map.of("message", "Job saved."));
    }

    @DeleteMapping("/{jobId}")
    public ResponseEntity<Void> unsaveJob(@PathVariable Long jobId, Authentication authentication) {
        jobService.unsaveJob(jobId, userId(authentication));
        return ResponseEntity.noContent().build();
    }

    private Long userId(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        return claims.get("userId", Long.class);
    }
}
