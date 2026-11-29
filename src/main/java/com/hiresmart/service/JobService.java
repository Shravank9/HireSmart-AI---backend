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
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JobService(JobRepository jobRepository,
                      RecruiterRepository recruiterRepository,
                      CompanyRepository companyRepository,
                      UserRepository userRepository) {
        this.jobRepository = jobRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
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
        return mapToDto(job);
    }

    @Transactional
    public JobDtos.JobResponse createJob(JobDtos.JobCreateRequest request, Long userId) {
        String companyName = (request.getCompanyName() != null && !request.getCompanyName().isBlank())
                ? request.getCompanyName().trim() : "Hiring Company";

        Company company = companyRepository.findByName(companyName).orElseGet(() -> {
            Company c = new Company();
            c.setName(companyName);
            c.setIndustry("Technology & Software");
            return companyRepository.save(c);
        });

        Recruiter recruiter = recruiterRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId).orElse(null);
            Recruiter r = new Recruiter();
            r.setUser(user);
            r.setCompany(company);
            return recruiterRepository.save(r);
        });

        if (recruiter.getCompany() == null || !company.getName().equalsIgnoreCase(recruiter.getCompany().getName())) {
            recruiter.setCompany(company);
            recruiter = recruiterRepository.save(recruiter);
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
        return mapToDto(job);
    }

    public List<JobDtos.JobResponse> getJobsByCompany(Long companyId) {
        return jobRepository.findByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<JobDtos.JobResponse> getJobsForRecruiter(Long userId) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId).orElse(null);
        if (recruiter != null && recruiter.getCompany() != null) {
            return getJobsByCompany(recruiter.getCompany().getId());
        }
        return jobRepository.findAll().stream()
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
}
