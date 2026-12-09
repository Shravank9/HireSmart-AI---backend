package com.hiresmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class ProfileDtos {
    private ProfileDtos() {}

    public record EducationItem(String degree, String institution, String graduationYear, String cgpa) {}
    public record ExperienceItem(String id, String role, String company, String duration, String location, String description) {}
    public record ProjectItem(String id, String title, String tech, String description, String githubUrl, String liveUrl) {}
    public record CertificateItem(String id, String name, String issuer, String issueDate, String credentialUrl) {}
    public record AchievementItem(String id, String title, String year, String description) {}

    public record CandidateProfileRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Size(max = 30) String phone,
            @Size(max = 150) String title,
            @Size(max = 150) String location,
            @Size(max = 5000) String bio,
            @Size(max = 30) List<EducationItem> education,
            @Size(max = 100) List<String> skills,
            @Size(max = 50) List<ExperienceItem> experiences,
            @Size(max = 50) List<ProjectItem> projects,
            @Size(max = 50) List<CertificateItem> certifications,
            @Size(max = 50) List<AchievementItem> achievements,
            @Size(max = 50) List<String> preferredJobRoles,
            @Size(max = 50) List<String> preferredLocations,
            BigDecimal expectedSalary,
            @Size(max = 2000) String careerInterests,
            @Size(max = 500) String linkedinUrl,
            @Size(max = 500) String githubUrl,
            @Size(max = 500) String portfolioUrl
    ) {}

    public record CandidateProfileResponse(
            Long userId,
            String email,
            String fullName,
            String phone,
            String title,
            String location,
            String bio,
            List<EducationItem> education,
            List<String> skills,
            List<ExperienceItem> experiences,
            List<ProjectItem> projects,
            List<CertificateItem> certifications,
            List<AchievementItem> achievements,
            List<String> preferredJobRoles,
            List<String> preferredLocations,
            BigDecimal expectedSalary,
            String careerInterests,
            String linkedinUrl,
            String githubUrl,
            String portfolioUrl
    ) {}

    public record RecruiterProfileRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(max = 100) String designation,
            @Size(max = 100) String department,
            @NotBlank @Size(max = 200) String companyName,
            @NotBlank @Email @Size(max = 254) String companyEmail,
            @NotBlank @Pattern(regexp = "^https?://.+", message = "Company website must use http or https.") @Size(max = 500) String companyWebsite,
            @NotBlank @Size(max = 5000) String companyDescription,
            @NotBlank @Size(max = 100) String industry,
            @NotBlank @Size(max = 150) String companyLocation,
            @Size(max = 500) String companyLogoUrl
    ) {}

    public record RecruiterProfileResponse(
            Long userId,
            String email,
            String fullName,
            String phone,
            String designation,
            String department,
            String companyName,
            String companyEmail,
            String companyWebsite,
            String companyDescription,
            String industry,
            String companyLocation,
            String companyLogoUrl
    ) {}
}
