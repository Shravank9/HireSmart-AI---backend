package com.hiresmart.controller;

import com.hiresmart.dto.JobDtos;
import com.hiresmart.service.JobService;
import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<List<JobDtos.JobResponse>> getAllJobs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String experienceLevel,
            @RequestParam(required = false) BigDecimal minSalary,
            @RequestParam(required = false) String skill) {
        return ResponseEntity.ok(jobService.getAllJobs(search, location, employmentType, experienceLevel, minSalary, skill));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobDtos.JobResponse> getJobById(@PathVariable Long id) {
        return ResponseEntity.ok(jobService.getJobById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<JobDtos.JobResponse> createJob(@Valid @RequestBody JobDtos.JobCreateRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.ok(jobService.createJob(request, userId(authentication)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<JobDtos.JobResponse> updateJob(@PathVariable Long id,
                                                         @Valid @RequestBody JobDtos.JobCreateRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.ok(jobService.updateJob(id, request, userId(authentication)));
    }

    @PutMapping("/{id}/close")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<JobDtos.JobResponse> closeJob(@PathVariable Long id,
                                                        Authentication authentication) {
        return ResponseEntity.ok(jobService.closeJob(id, userId(authentication)));
    }

    @GetMapping("/company/{companyId}")
    public ResponseEntity<List<JobDtos.JobResponse>> getJobsByCompany(@PathVariable Long companyId) {
        return ResponseEntity.ok(jobService.getJobsByCompany(companyId));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> handleValidationOrState(RuntimeException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage() != null ? ex.getMessage() : "Invalid job request."));
    }

    private Long userId(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        return claims.get("userId", Long.class);
    }
}
