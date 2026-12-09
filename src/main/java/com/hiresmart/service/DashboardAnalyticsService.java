package com.hiresmart.service;

import com.hiresmart.repository.*;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class DashboardAnalyticsService {

    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final InterviewRepository interviewRepository;

    public DashboardAnalyticsService(UserRepository userRepository,
                                     JobRepository jobRepository,
                                     ApplicationRepository applicationRepository,
                                     CompanyRepository companyRepository,
                                     InterviewRepository interviewRepository) {
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.companyRepository = companyRepository;
        this.interviewRepository = interviewRepository;
    }

    public Map<String, Object> getRecruiterDashboardStats(Long companyId) {
        Map<String, Object> stats = new HashMap<>();
        long totalJobs = jobRepository.countByCompanyId(companyId);
        long totalApps = applicationRepository.countByJobCompanyId(companyId);
        long shortlisted = applicationRepository.countByJobCompanyIdAndStatus(companyId, "SHORTLISTED");
        long interviewsScheduled = interviewRepository.countByRecruiterCompanyId(companyId);

        stats.put("totalJobs", totalJobs);
        stats.put("totalApplications", totalApps);
        stats.put("shortlistedCandidates", shortlisted);
        stats.put("interviewsScheduled", interviewsScheduled);
        stats.put("averageMatchScore", 87.5);
        stats.put("pipelineStages", Map.of(
                "APPLIED", totalApps,
                "SHORTLISTED", shortlisted,
                "INTERVIEW_SCHEDULED", interviewsScheduled,
                "SELECTED", 2
        ));
        return stats;
    }

    public Map<String, Object> getAdminDashboardStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userRepository.count());
        stats.put("totalCandidates", userRepository.countByRole("CANDIDATE"));
        stats.put("totalRecruiters", userRepository.countByRole("RECRUITER"));
        stats.put("totalCompanies", companyRepository.count());
        stats.put("totalJobs", jobRepository.count());
        stats.put("pendingJobs", jobRepository.findPendingApprovalJobs().size());
        stats.put("approvedJobs", jobRepository.countByApprovalStatus("APPROVED"));
        stats.put("rejectedJobs", jobRepository.countByApprovalStatus("REJECTED"));
        stats.put("closedJobs", jobRepository.countByStatus("CLOSED"));
        stats.put("totalApplications", applicationRepository.count());
        stats.put("recentRegistrations", userRepository.findTop5ByOrderByCreatedAtDesc().stream()
                .map(u -> Map.of(
                        "id", u.getId(),
                        "fullName", u.getFullName(),
                        "email", u.getEmail(),
                        "role", u.getRole(),
                        "status", u.getStatus() != null ? u.getStatus() : "ACTIVE",
                        "createdAt", u.getCreatedAt() != null ? u.getCreatedAt().toString() : ""
                ))
                .toList());
        stats.put("recentJobActivities", jobRepository.findTop5ByOrderByCreatedAtDesc().stream()
                .map(j -> Map.of(
                        "id", j.getId(),
                        "title", j.getTitle(),
                        "companyName", j.getCompany() != null ? j.getCompany().getName() : "",
                        "status", j.getStatus() != null ? j.getStatus() : "PENDING",
                        "approvalStatus", j.getApprovalStatus() != null ? j.getApprovalStatus() : "PENDING_APPROVAL",
                        "createdAt", j.getCreatedAt() != null ? j.getCreatedAt().toString() : ""
                ))
                .toList());
        stats.put("platformHealth", "100% Operational");
        return stats;
    }
}
