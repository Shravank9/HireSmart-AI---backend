package com.hiresmart.controller;

import com.hiresmart.dto.ApplicationDtos;
import com.hiresmart.entity.Interview;
import com.hiresmart.entity.Application;
import com.hiresmart.entity.Recruiter;
import com.hiresmart.repository.ApplicationRepository;
import com.hiresmart.repository.InterviewRepository;
import com.hiresmart.repository.RecruiterRepository;
import com.hiresmart.service.ApplicationService;
import com.hiresmart.service.DashboardAnalyticsService;
import com.hiresmart.service.EmailNotificationService;
import io.jsonwebtoken.Claims;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recruiter")
public class RecruiterController {

    private final DashboardAnalyticsService analyticsService;
    private final ApplicationService applicationService;
    private final RecruiterRepository recruiterRepository;
    private final InterviewRepository interviewRepository;
    private final ApplicationRepository applicationRepository;
    private final EmailNotificationService emailNotificationService;
    private final com.hiresmart.service.JobService jobService;

    public RecruiterController(DashboardAnalyticsService analyticsService,
                               ApplicationService applicationService,
                               RecruiterRepository recruiterRepository,
                               InterviewRepository interviewRepository,
                               ApplicationRepository applicationRepository,
                               EmailNotificationService emailNotificationService,
                               com.hiresmart.service.JobService jobService) {
        this.analyticsService = analyticsService;
        this.applicationService = applicationService;
        this.recruiterRepository = recruiterRepository;
        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.emailNotificationService = emailNotificationService;
        this.jobService = jobService;
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<List<com.hiresmart.dto.JobDtos.JobResponse>> getMyJobs(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        return ResponseEntity.ok(jobService.getJobsForRecruiter(userId));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> getDashboard(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Recruiter profile not found."));
        Long companyId = recruiter.getCompany().getId();
        return ResponseEntity.ok(analyticsService.getRecruiterDashboardStats(companyId));
    }

    @GetMapping("/candidates")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<List<ApplicationDtos.ApplicationResponse>> getCandidates(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Recruiter profile not found."));
        Long companyId = recruiter.getCompany().getId();
        return ResponseEntity.ok(applicationService.getApplicationsForCompany(companyId));
    }

    @PostMapping("/interviews")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<?> scheduleInterview(@RequestBody Map<String, Object> payload, Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        Object applicationIdValue = payload.get("applicationId");
        Object scheduledTimeValue = payload.get("scheduledTime");
        Object meetingLinkValue = payload.get("meetingLink");
        if (applicationIdValue == null || scheduledTimeValue == null || meetingLinkValue == null) {
            throw new IllegalArgumentException("Application, interview time, and meeting link are required.");
        }
        Long applicationId = Long.valueOf(applicationIdValue.toString());
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found."));
        if (application.getJob().getRecruiter() == null
                || !userId.equals(application.getJob().getRecruiter().getUser().getId())) {
            throw new AccessDeniedException("You can only schedule interviews for your own job applicants.");
        }
        String scheduledTime = scheduledTimeValue.toString();
        LocalDateTime interviewTime = LocalDateTime.parse(scheduledTime);
        if (!interviewTime.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Interview time must be in the future.");
        }
        String meetingLink = meetingLinkValue.toString();
        URI meetingUri = URI.create(meetingLink);
        if (!"https".equalsIgnoreCase(meetingUri.getScheme()) || meetingUri.getHost() == null) {
            throw new IllegalArgumentException("Meeting link must be a valid HTTPS URL.");
        }
        String candidateEmail = application.getCandidate().getUser().getEmail();
        String candidateName = application.getCandidate().getUser().getFullName();
        String jobTitle = application.getJob().getTitle();
        Interview interview = new Interview();
        interview.setApplication(application);
        interview.setRecruiter(application.getJob().getRecruiter());
        interview.setCandidate(application.getCandidate());
        interview.setScheduledTime(interviewTime);
        interview.setMeetingLink(meetingLink);
        interview.setInterviewType("TECHNICAL");
        interviewRepository.save(interview);
        emailNotificationService.sendInterviewInvitation(candidateEmail, candidateName, jobTitle, scheduledTime, meetingLink);

        return ResponseEntity.ok(Map.of(
                "message", "Interview invitation queued for the applicant.",
                "meetingLink", meetingLink,
                "scheduledTime", scheduledTime
        ));
    }
}
