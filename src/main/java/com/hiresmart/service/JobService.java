package com.hiresmart.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.JobDtos;
import com.hiresmart.entity.*;
import com.hiresmart.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final RecruiterRepository recruiterRepository;
    private final InAppNotificationService notificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JobService(JobRepository jobRepository,
                      RecruiterRepository recruiterRepository,
                      InAppNotificationService notificationService) {
        this.jobRepository = jobRepository;
        this.recruiterRepository = recruiterRepository;
        this.notificationService = notificationService;
    }

    public List<JobDtos.JobResponse> getAllJobs(String search) {
        List<Job> jobs;
        if (search != null && !search.trim().isEmpty()) {
            jobs = jobRepository.searchActiveJobs(search.trim());
        } else {
            jobs = jobRepository.findByStatusAndApprovalStatus("ACTIVE", "APPROVED");
        }
        return jobs.stream().map(this::mapToDto).collect(Collectors.toList());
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
        return mapToDto(job);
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
