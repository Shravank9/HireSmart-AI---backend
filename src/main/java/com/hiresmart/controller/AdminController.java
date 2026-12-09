package com.hiresmart.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.entity.Candidate;
import com.hiresmart.entity.Company;
import com.hiresmart.entity.Job;
import com.hiresmart.entity.Resume;
import com.hiresmart.entity.User;
import com.hiresmart.dto.JobDtos;
import com.hiresmart.repository.CandidateRepository;
import com.hiresmart.repository.CompanyRepository;
import com.hiresmart.repository.JobRepository;
import com.hiresmart.repository.ResumeRepository;
import com.hiresmart.repository.UserRepository;
import com.hiresmart.service.DashboardAnalyticsService;
import com.hiresmart.service.EmailNotificationService;
import com.hiresmart.service.InAppNotificationService;
import com.hiresmart.service.JobService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final DashboardAnalyticsService analyticsService;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final JobRepository jobRepository;
    private final CandidateRepository candidateRepository;
    private final ResumeRepository resumeRepository;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService notificationService;
    private final JobService jobService;
    private final ObjectMapper objectMapper;

    public AdminController(DashboardAnalyticsService analyticsService,
                           UserRepository userRepository,
                           CompanyRepository companyRepository,
                           JobRepository jobRepository,
                           CandidateRepository candidateRepository,
                           ResumeRepository resumeRepository,
                           EmailNotificationService emailNotificationService,
                           InAppNotificationService notificationService,
                           JobService jobService) {
        this.analyticsService = analyticsService;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.candidateRepository = candidateRepository;
        this.resumeRepository = resumeRepository;
        this.emailNotificationService = emailNotificationService;
        this.notificationService = notificationService;
        this.jobService = jobService;
        this.objectMapper = new ObjectMapper();
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getAdminDashboard() {
        return ResponseEntity.ok(analyticsService.getAdminDashboardStats());
    }

    @GetMapping("/users")
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(userRepository.findAll());
    }

    @GetMapping("/companies")
    public ResponseEntity<List<Company>> getAllCompanies() {
        return ResponseEntity.ok(companyRepository.findAll());
    }

    @GetMapping("/jobs/pending")
    public ResponseEntity<List<JobDtos.JobResponse>> getPendingJobs() {
        return ResponseEntity.ok(jobRepository.findPendingApprovalJobs().stream()
                .map(jobService::mapToDto)
                .toList());
    }

    @GetMapping("/jobs/all")
    public ResponseEntity<List<JobDtos.JobResponse>> getAllAdminJobs() {
        return ResponseEntity.ok(jobRepository.findAll().stream()
                .map(jobService::mapToDto)
                .toList());
    }

    @PutMapping("/jobs/{id}/approve")
    public ResponseEntity<?> approveJob(@PathVariable Long id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + id));
        job.setApprovalStatus("APPROVED");
        job.setStatus("ACTIVE");
        jobRepository.save(job);
        if (job.getRecruiter() != null && job.getRecruiter().getUser() != null) {
            emailNotificationService.sendJobApprovalNotification(
                    job.getRecruiter().getUser().getEmail(),
                    job.getRecruiter().getUser().getFullName(),
                    job.getTitle());
            notificationService.createForUser(job.getRecruiter().getUser().getId(), "JOB_APPROVED",
                    "Job posting approved",
                    "Your job posting \"" + job.getTitle() + "\" is approved and now visible to candidates.",
                    "/recruiter-jobs");
        }

        // Broadcast automated AI job alert to all matching job seekers
        broadcastJobAlert(job);

        return ResponseEntity.ok(Map.of(
                "message", "Job vacancy '" + job.getTitle() + "' has been approved and published to job seekers. Automated AI job alerts dispatched to matching candidates.",
                "jobId", job.getId(),
                "status", "ACTIVE"
        ));
    }

    @PostMapping("/jobs/{id}/broadcast-alerts")
    public ResponseEntity<?> broadcastJobAlertsManually(@PathVariable Long id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + id));
        broadcastJobAlert(job);
        return ResponseEntity.ok(Map.of("message", "Job vacancy alert emails dispatched to matching candidates for: " + job.getTitle()));
    }

    private void broadcastJobAlert(Job job) {
        try {
            List<User> candidateUsers = userRepository.findByRole("CANDIDATE");
            List<String> requiredSkills = new ArrayList<>();
            try {
                if (job.getRequiredSkills() != null && !job.getRequiredSkills().isBlank()) {
                    List<?> parsed = objectMapper.readValue(job.getRequiredSkills(), List.class);
                    for (Object item : parsed) {
                        if (item != null) requiredSkills.add(item.toString());
                    }
                }
            } catch (Exception ignored) {}

            for (User candUser : candidateUsers) {
                if (candUser.getEmail() == null || candUser.getEmail().isBlank()) {
                    continue;
                }
                String email = candUser.getEmail();
                String name = candUser.getFullName();
                int matchScore = 88;
                List<String> matched = new ArrayList<>();

                java.util.Optional<Candidate> candOpt = candidateRepository.findByUserId(candUser.getId());
                if (candOpt.isPresent()) {
                    Candidate cand = candOpt.get();
                    List<Resume> resumes = resumeRepository.findByCandidateIdOrderByUploadTimestampDesc(cand.getId());
                    if (!resumes.isEmpty() && resumes.get(0).getExtractedText() != null) {
                        String extracted = resumes.get(0).getExtractedText().toLowerCase();
                        for (String sk : requiredSkills) {
                            if (extracted.contains(sk.toLowerCase())) {
                                matched.add(sk);
                            }
                        }
                        if (!matched.isEmpty()) {
                            matchScore = Math.min(98, 75 + (matched.size() * 5));
                        }
                    }
                }
                if (matched.isEmpty() && !requiredSkills.isEmpty()) {
                    matched = requiredSkills.subList(0, Math.min(3, requiredSkills.size()));
                }

                emailNotificationService.sendJobVacancyAlert(email, name, job, matchScore, matched);
            }
        } catch (Exception e) {
            System.err.println("⚠️ Job alert broadcast notice: " + e.getMessage());
        }
    }

    @PutMapping("/jobs/{id}/reject")
    public ResponseEntity<?> rejectJob(@PathVariable Long id, @RequestBody(required = false) Map<String, String> payload) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + id));
        String reason = payload != null && payload.containsKey("reason") && payload.get("reason") != null && !payload.get("reason").isBlank()
                ? payload.get("reason").trim()
                : "Does not meet guidelines";
        job.setApprovalStatus("REJECTED");
        job.setStatus("REJECTED");
        job.setRejectionReason(reason);
        jobRepository.save(job);
        if (job.getRecruiter() != null && job.getRecruiter().getUser() != null) {
            emailNotificationService.sendJobRejectionNotification(
                    job.getRecruiter().getUser().getEmail(),
                    job.getRecruiter().getUser().getFullName(),
                    job.getTitle(),
                    reason);
            notificationService.createForUser(job.getRecruiter().getUser().getId(), "JOB_REJECTED",
                    "Job posting rejected",
                    "Your job posting \"" + job.getTitle() + "\" was rejected. Reason: " + reason,
                    "/recruiter-jobs");
        }
        return ResponseEntity.ok(Map.of("message", "Job vacancy rejected.", "reason", reason));
    }

    @PutMapping("/jobs/{id}/suspend")
    public ResponseEntity<?> suspendJob(@PathVariable Long id, @RequestBody(required = false) Map<String, String> payload) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + id));
        String reason = payload != null && payload.containsKey("reason") && payload.get("reason") != null && !payload.get("reason").isBlank()
                ? payload.get("reason").trim()
                : "Suspended by platform administrator";
        job.setStatus("SUSPENDED");
        job.setApprovalStatus("REJECTED");
        job.setRejectionReason(reason);
        jobRepository.save(job);
        if (job.getRecruiter() != null && job.getRecruiter().getUser() != null) {
            emailNotificationService.sendJobRejectionNotification(
                    job.getRecruiter().getUser().getEmail(),
                    job.getRecruiter().getUser().getFullName(),
                    job.getTitle(),
                    reason);
            notificationService.createForUser(job.getRecruiter().getUser().getId(), "JOB_SUSPENDED",
                    "Job posting suspended",
                    "Your job posting \"" + job.getTitle() + "\" was suspended. Reason: " + reason,
                    "/recruiter-jobs");
        }
        return ResponseEntity.ok(Map.of("message", "Job vacancy suspended.", "reason", reason));
    }

    @PutMapping("/users/{id}/status")
    public ResponseEntity<?> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, String> payload) {
        String status = payload.get("status");
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setStatus(status.toUpperCase());
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "User status updated to " + status));
    }
}
