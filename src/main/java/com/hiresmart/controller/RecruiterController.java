package com.hiresmart.controller;

import com.hiresmart.dto.ApplicationDtos;
import com.hiresmart.dto.ProfileDtos;
import com.hiresmart.entity.Company;
import com.hiresmart.entity.Interview;
import com.hiresmart.entity.Application;
import com.hiresmart.entity.Recruiter;
import com.hiresmart.repository.ApplicationRepository;
import com.hiresmart.repository.CompanyRepository;
import com.hiresmart.repository.InterviewRepository;
import com.hiresmart.repository.RecruiterRepository;
import com.hiresmart.repository.UserRepository;
import com.hiresmart.service.ApplicationService;
import com.hiresmart.service.DashboardAnalyticsService;
import com.hiresmart.service.EmailNotificationService;
import com.hiresmart.service.InAppNotificationService;
import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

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
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final InterviewRepository interviewRepository;
    private final ApplicationRepository applicationRepository;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService notificationService;
    private final com.hiresmart.service.JobService jobService;

    public RecruiterController(DashboardAnalyticsService analyticsService,
                               ApplicationService applicationService,
                               RecruiterRepository recruiterRepository,
                               CompanyRepository companyRepository,
                               UserRepository userRepository,
                               InterviewRepository interviewRepository,
                               ApplicationRepository applicationRepository,
                               EmailNotificationService emailNotificationService,
                               InAppNotificationService notificationService,
                               com.hiresmart.service.JobService jobService) {
        this.analyticsService = analyticsService;
        this.applicationService = applicationService;
        this.recruiterRepository = recruiterRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.emailNotificationService = emailNotificationService;
        this.notificationService = notificationService;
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

    @GetMapping("/profile")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<ProfileDtos.RecruiterProfileResponse> getProfile(Authentication authentication) {
        Recruiter recruiter = findRecruiter(userId(authentication));
        return ResponseEntity.ok(toProfileResponse(recruiter));
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('RECRUITER')")
    @Transactional
    public ResponseEntity<ProfileDtos.RecruiterProfileResponse> updateProfile(
            @Valid @RequestBody ProfileDtos.RecruiterProfileRequest request,
            Authentication authentication) {
        Recruiter recruiter = findRecruiter(userId(authentication));
        Company company = recruiter.getCompany();
        boolean companyDetailsChanged = !same(company.getName(), request.companyName())
                || !same(company.getWebsite(), request.companyWebsite())
                || !same(company.getDescription(), request.companyDescription())
                || !same(company.getIndustry(), request.industry())
                || !same(company.getLocation(), request.companyLocation())
                || !same(company.getLogoUrl(), request.companyLogoUrl());
        if (companyDetailsChanged && recruiterRepository.findByCompanyId(company.getId()).size() > 1) {
            throw new AccessDeniedException("Only a company administrator can edit shared company details.");
        }
        companyRepository.findByName(request.companyName().trim())
                .filter(existing -> !existing.getId().equals(company.getId()))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("A company with this name already exists.");
                });

        recruiter.getUser().setFullName(request.fullName().trim());
        recruiter.getUser().setUpdatedAt(LocalDateTime.now());
        userRepository.save(recruiter.getUser());
        recruiter.setPhone(clean(request.phone()));
        recruiter.setTitle(clean(request.designation()));
        recruiter.setDepartment(clean(request.department()));
        recruiter.setCompanyEmail(clean(request.companyEmail()));
        recruiter.setUpdatedAt(LocalDateTime.now());
        company.setName(request.companyName().trim());
        company.setWebsite(clean(request.companyWebsite()));
        company.setDescription(clean(request.companyDescription()));
        company.setIndustry(clean(request.industry()));
        company.setLocation(clean(request.companyLocation()));
        company.setLogoUrl(clean(request.companyLogoUrl()));
        company.setUpdatedAt(LocalDateTime.now());
        companyRepository.save(company);
        return ResponseEntity.ok(toProfileResponse(recruiterRepository.save(recruiter)));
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
        notificationService.createForUser(application.getCandidate().getUser().getId(), "INTERVIEW_SCHEDULED",
                "Interview scheduled",
                "An interview for " + jobTitle + " is scheduled for " + interviewTime + ".",
                "/candidate-pipeline");

        return ResponseEntity.ok(Map.of(
                "message", "Interview invitation queued for the applicant.",
                "meetingLink", meetingLink,
                "scheduledTime", scheduledTime
        ));
    }

    private Long userId(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        return claims.get("userId", Long.class);
    }

    private Recruiter findRecruiter(Long userId) {
        return recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Recruiter profile not found."));
    }

    private ProfileDtos.RecruiterProfileResponse toProfileResponse(Recruiter recruiter) {
        Company company = recruiter.getCompany();
        return new ProfileDtos.RecruiterProfileResponse(
                recruiter.getUser().getId(),
                recruiter.getUser().getEmail(),
                recruiter.getUser().getFullName(),
                recruiter.getPhone(),
                recruiter.getTitle(),
                recruiter.getDepartment(),
                company.getName(),
                recruiter.getCompanyEmail(),
                company.getWebsite(),
                company.getDescription(),
                company.getIndustry(),
                company.getLocation(),
                company.getLogoUrl()
        );
    }

    private boolean same(String first, String second) {
        return java.util.Objects.equals(
                first != null ? first.trim() : null,
                second != null ? second.trim() : null);
    }

    private String clean(String value) {
        return value != null && !value.isBlank() ? value.trim() : null;
    }
}
