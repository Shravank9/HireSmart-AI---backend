package com.hiresmart.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.JobDtos;
import com.hiresmart.entity.*;
import com.hiresmart.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final RecruiterRepository recruiterRepository;
    private final CandidateRepository candidateRepository;
    private final SavedJobRepository savedJobRepository;
    private final InAppNotificationService notificationService;
    private final EmailNotificationService emailNotificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JobService(JobRepository jobRepository,
                      RecruiterRepository recruiterRepository,
                      CandidateRepository candidateRepository,
                      SavedJobRepository savedJobRepository,
                      InAppNotificationService notificationService,
                      EmailNotificationService emailNotificationService) {
        this.jobRepository = jobRepository;
        this.recruiterRepository = recruiterRepository;
        this.candidateRepository = candidateRepository;
        this.savedJobRepository = savedJobRepository;
        this.notificationService = notificationService;
        this.emailNotificationService = emailNotificationService;
    }

    public List<JobDtos.JobResponse> getAllJobs(String search) {
        return getAllJobs(search, null, null, null, null, null);
    }

    public List<JobDtos.JobResponse> getAllJobs(String search,
                                                String location,
                                                String employmentType,
                                                String experienceLevel,
                                                BigDecimal minSalary,
                                                String skill) {
        List<Job> jobs;
        if (search != null && !search.trim().isEmpty()) {
            jobs = jobRepository.searchActiveJobs(search.trim());
        } else {
            jobs = jobRepository.findByStatusAndApprovalStatus("ACTIVE", "APPROVED");
        }
        return jobs.stream()
                .filter(j -> location == null || location.isBlank()
                        || (j.getLocation() != null && j.getLocation().toLowerCase().contains(location.trim().toLowerCase())))
                .filter(j -> employmentType == null || employmentType.isBlank() || "ALL".equalsIgnoreCase(employmentType)
                        || (j.getEmploymentType() != null && j.getEmploymentType().equalsIgnoreCase(employmentType.trim())))
                .filter(j -> experienceLevel == null || experienceLevel.isBlank() || "ALL".equalsIgnoreCase(experienceLevel)
                        || (j.getExperienceLevel() != null && j.getExperienceLevel().toLowerCase().contains(experienceLevel.trim().toLowerCase())))
                .filter(j -> minSalary == null
                        || (j.getMaxSalary() != null && j.getMaxSalary().compareTo(minSalary) >= 0)
                        || (j.getMinSalary() != null && j.getMinSalary().compareTo(minSalary) >= 0))
                .filter(j -> skill == null || skill.isBlank() || "All".equalsIgnoreCase(skill)
                        || (j.getRequiredSkills() != null && j.getRequiredSkills().toLowerCase().contains(skill.trim().toLowerCase())))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public JobDtos.JobResponse getJobById(Long id) {
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + id));
        if (!"ACTIVE".equals(job.getStatus()) || !"APPROVED".equals(job.getApprovalStatus())) {
            throw new IllegalArgumentException("Job not found with id: " + id);
        }
        return mapToDto(job);
    }

    @Transactional
    public JobDtos.JobResponse createJob(JobDtos.JobCreateRequest request, Long userId) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Recruiter profile not found."));
        Company company = recruiter.getCompany();
        if (company == null) {
            throw new IllegalStateException("Recruiter profile is not linked to a company.");
        }
        if (isBlank(recruiter.getTitle())
                || isBlank(recruiter.getPhone())
                || isBlank(recruiter.getCompanyEmail())
                || isBlank(company.getWebsite())
                || isBlank(company.getLocation())
                || isBlank(company.getIndustry())
                || isBlank(company.getDescription())) {
            throw new IllegalStateException("Complete your recruiter and company profile before posting a job.");
        }

        Job job = new Job();
        job.setCompany(company);
        job.setRecruiter(recruiter);
        job.setTitle(request.getTitle().trim());
        job.setDepartment(request.getDepartment() != null ? request.getDepartment().trim() : "Engineering");
        String desc = (request.getDescription() != null && !request.getDescription().isBlank())
                ? request.getDescription().trim()
                : (request.getTitle().trim() + " vacancy at " + company.getName() + ".");
        job.setDescription(desc);
        job.setLocation(request.getLocation() != null && !request.getLocation().isBlank() ? request.getLocation().trim() : "Hyderabad, Telangana");
        job.setEmploymentType(request.getEmploymentType() != null ? request.getEmploymentType() : "FULL_TIME");
        job.setExperienceLevel(request.getExperienceLevel() != null ? request.getExperienceLevel() : "Fresher / Entry Level (0-1 yrs)");
        job.setMinSalary(request.getMinSalary());
        job.setMaxSalary(request.getMaxSalary());
        job.setCurrency(request.getCurrency() != null ? request.getCurrency() : "INR");
        job.setStatus("PENDING");
        job.setApprovalStatus("PENDING_APPROVAL");
        job.setVacanciesCount(request.getVacanciesCount() != null && request.getVacanciesCount() > 0 ? request.getVacanciesCount() : 1);

        try {
            if (request.getRequiredSkills() != null && !request.getRequiredSkills().isEmpty()) {
                job.setRequiredSkills(objectMapper.writeValueAsString(request.getRequiredSkills()));
            } else {
                job.setRequiredSkills("[\"Core Technical Skills\"]");
            }
        } catch (JsonProcessingException e) {
            job.setRequiredSkills("[]");
        }

        job = jobRepository.save(job);
        notificationService.createForRole("ADMIN", "JOB_PENDING_APPROVAL",
                "Job awaiting review",
                job.getTitle() + " at " + company.getName() + " was submitted for approval.",
                "/admin-dashboard");
        if (recruiter.getUser() != null) {
            notificationService.createForUser(recruiter.getUser().getId(), "JOB_SUBMITTED",
                    "Job posting submitted",
                    "Your job posting \"" + job.getTitle() + "\" is pending admin approval.",
                    "/recruiter-jobs");
            try {
                emailNotificationService.sendJobSubmissionNotification(
                        recruiter.getUser().getEmail(),
                        recruiter.getUser().getFullName(),
                        job.getTitle(),
                        company.getName());
            } catch (Exception ignored) {}
        }
        return mapToDto(job);
    }

    @Transactional
    public JobDtos.JobResponse updateJob(Long jobId, JobDtos.JobCreateRequest request, Long userId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + jobId));
        if (job.getRecruiter() == null || job.getRecruiter().getUser() == null
                || !job.getRecruiter().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to edit this job posting.");
        }
        if ("CLOSED".equalsIgnoreCase(job.getStatus())) {
            throw new IllegalStateException("Closed jobs cannot be edited.");
        }
        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            job.setTitle(request.getTitle().trim());
        }
        if (request.getDepartment() != null && !request.getDepartment().isBlank()) {
            job.setDepartment(request.getDepartment().trim());
        }
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            job.setDescription(request.getDescription().trim());
        }
        if (request.getLocation() != null && !request.getLocation().isBlank()) {
            job.setLocation(request.getLocation().trim());
        }
        if (request.getEmploymentType() != null && !request.getEmploymentType().isBlank()) {
            job.setEmploymentType(request.getEmploymentType().trim());
        }
        if (request.getExperienceLevel() != null && !request.getExperienceLevel().isBlank()) {
            job.setExperienceLevel(request.getExperienceLevel().trim());
        }
        if (request.getMinSalary() != null) job.setMinSalary(request.getMinSalary());
        if (request.getMaxSalary() != null) job.setMaxSalary(request.getMaxSalary());
        if (request.getVacanciesCount() != null && request.getVacanciesCount() > 0) {
            job.setVacanciesCount(request.getVacanciesCount());
        }
        if (request.getRequiredSkills() != null && !request.getRequiredSkills().isEmpty()) {
            try {
                job.setRequiredSkills(objectMapper.writeValueAsString(request.getRequiredSkills()));
            } catch (JsonProcessingException ignored) {}
        }
        job.setStatus("PENDING");
        job.setApprovalStatus("PENDING_APPROVAL");
        job.setRejectionReason(null);
        job.setUpdatedAt(LocalDateTime.now());
        job = jobRepository.save(job);
        notificationService.createForRole("ADMIN", "JOB_PENDING_APPROVAL",
                "Updated job awaiting review",
                job.getTitle() + " at " + job.getCompany().getName() + " was updated and requires approval.",
                "/admin-dashboard");
        return mapToDto(job);
    }

    @Transactional
    public JobDtos.JobResponse closeJob(Long jobId, Long userId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found with id: " + jobId));
        if (job.getRecruiter() == null || job.getRecruiter().getUser() == null
                || !job.getRecruiter().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to close this job posting.");
        }
        job.setStatus("CLOSED");
        job.setUpdatedAt(LocalDateTime.now());
        return mapToDto(jobRepository.save(job));
    }

    @Transactional(readOnly = true)
    public List<JobDtos.JobResponse> getSavedJobs(Long userId) {
        Candidate candidate = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found."));
        return savedJobRepository.findByCandidateIdOrderBySavedAtDesc(candidate.getId()).stream()
                .map(SavedJob::getJob)
                .filter(j -> "ACTIVE".equals(j.getStatus()) && "APPROVED".equals(j.getApprovalStatus()))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public void saveJob(Long jobId, Long userId) {
        Candidate candidate = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found."));
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found."));
        if (!"ACTIVE".equals(job.getStatus()) || !"APPROVED".equals(job.getApprovalStatus())) {
            throw new IllegalArgumentException("Only approved active jobs can be saved.");
        }
        if (savedJobRepository.findByCandidateIdAndJobId(candidate.getId(), jobId).isPresent()) {
            return;
        }
        SavedJob saved = new SavedJob();
        saved.setCandidate(candidate);
        saved.setJob(job);
        savedJobRepository.save(saved);
    }

    @Transactional
    public void unsaveJob(Long jobId, Long userId) {
        Candidate candidate = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found."));
        savedJobRepository.deleteByCandidateIdAndJobId(candidate.getId(), jobId);
    }

    public List<JobDtos.JobResponse> getJobsByCompany(Long companyId) {
        return jobRepository.findByCompanyIdAndStatusAndApprovalStatus(companyId, "ACTIVE", "APPROVED").stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<JobDtos.JobResponse> getJobsForRecruiter(Long userId) {
        return jobRepository.findByRecruiterUserId(userId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public JobDtos.JobResponse mapToDto(Job job) {
        JobDtos.JobResponse dto = new JobDtos.JobResponse();
        dto.setId(job.getId());
        dto.setTitle(job.getTitle());
        dto.setDepartment(job.getDepartment());
        dto.setDescription(job.getDescription());
        dto.setLocation(job.getLocation());
        dto.setEmploymentType(job.getEmploymentType());
        dto.setExperienceLevel(job.getExperienceLevel());
        dto.setMinSalary(job.getMinSalary());
        dto.setMaxSalary(job.getMaxSalary());
        dto.setCurrency(job.getCurrency());
        dto.setStatus(job.getStatus());
        dto.setApprovalStatus(job.getApprovalStatus());
        dto.setRejectionReason(job.getRejectionReason());
        dto.setVacanciesCount(job.getVacanciesCount());
        dto.setCompanyId(job.getCompany().getId());
        dto.setCompanyName(job.getCompany().getName());
        dto.setCompanyLogo(job.getCompany().getLogoUrl());
        dto.setPostedAt(job.getCreatedAt() != null ? job.getCreatedAt().toString() : java.time.LocalDateTime.now().toString());

        try {
            dto.setRequiredSkills(objectMapper.readValue(job.getRequiredSkills(), new TypeReference<List<String>>() {}));
        } catch (Exception e) {
            dto.setRequiredSkills(Collections.emptyList());
        }

        return dto;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
