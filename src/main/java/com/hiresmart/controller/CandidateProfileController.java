package com.hiresmart.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.ProfileDtos;
import com.hiresmart.entity.Candidate;
import com.hiresmart.entity.User;
import com.hiresmart.repository.CandidateRepository;
import com.hiresmart.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/candidate/profile")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateProfileController {
    private final CandidateRepository candidateRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public CandidateProfileController(CandidateRepository candidateRepository,
                                      UserRepository userRepository,
                                      ObjectMapper objectMapper) {
        this.candidateRepository = candidateRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ProfileDtos.CandidateProfileResponse> getProfile(Authentication authentication) {
        Candidate candidate = findCandidate(userId(authentication));
        return ResponseEntity.ok(toResponse(candidate));
    }

    @PutMapping
    @Transactional
    public ResponseEntity<ProfileDtos.CandidateProfileResponse> updateProfile(
            @Valid @RequestBody ProfileDtos.CandidateProfileRequest request,
            Authentication authentication) {
        Candidate candidate = findCandidate(userId(authentication));
        User user = candidate.getUser();
        user.setFullName(request.fullName().trim());
        user.setUpdatedAt(java.time.LocalDateTime.now());
        userRepository.save(user);

        candidate.setPhone(clean(request.phone()));
        candidate.setTitle(clean(request.title()));
        candidate.setLocation(clean(request.location()));
        candidate.setBio(clean(request.bio()));
        candidate.setEducationJson(writeJson(emptyIfNull(request.education())));
        candidate.setSkillsJson(writeJson(emptyIfNull(request.skills())));
        candidate.setExperienceJson(writeJson(emptyIfNull(request.experiences())));
        candidate.setProjectsJson(writeJson(emptyIfNull(request.projects())));
        candidate.setCertificationsJson(writeJson(emptyIfNull(request.certifications())));
        candidate.setAchievementsJson(writeJson(emptyIfNull(request.achievements())));
        candidate.setPreferredJobRolesJson(writeJson(emptyIfNull(request.preferredJobRoles())));
        candidate.setPreferredLocationsJson(writeJson(emptyIfNull(request.preferredLocations())));
        candidate.setExpectedSalary(request.expectedSalary());
        candidate.setCareerInterests(clean(request.careerInterests()));
        candidate.setLinkedinUrl(clean(request.linkedinUrl()));
        candidate.setGithubUrl(clean(request.githubUrl()));
        candidate.setPortfolioUrl(clean(request.portfolioUrl()));
        candidate.setUpdatedAt(java.time.LocalDateTime.now());

        return ResponseEntity.ok(toResponse(candidateRepository.save(candidate)));
    }

    private Candidate findCandidate(Long userId) {
        return candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found."));
    }

    private Long userId(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        return claims.get("userId", Long.class);
    }

    private ProfileDtos.CandidateProfileResponse toResponse(Candidate candidate) {
        User user = candidate.getUser();
        return new ProfileDtos.CandidateProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                candidate.getPhone(),
                candidate.getTitle(),
                candidate.getLocation(),
                candidate.getBio(),
                readList(candidate.getEducationJson(), new TypeReference<>() {}),
                readList(candidate.getSkillsJson(), new TypeReference<>() {}),
                readList(candidate.getExperienceJson(), new TypeReference<>() {}),
                readList(candidate.getProjectsJson(), new TypeReference<>() {}),
                readList(candidate.getCertificationsJson(), new TypeReference<>() {}),
                readList(candidate.getAchievementsJson(), new TypeReference<>() {}),
                readList(candidate.getPreferredJobRolesJson(), new TypeReference<>() {}),
                readList(candidate.getPreferredLocationsJson(), new TypeReference<>() {}),
                candidate.getExpectedSalary(),
                candidate.getCareerInterests(),
                candidate.getLinkedinUrl(),
                candidate.getGithubUrl(),
                candidate.getPortfolioUrl()
        );
    }

    private <T> List<T> readList(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<T> result = objectMapper.readValue(json, type);
            return result != null ? result : List.of();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored candidate profile data is invalid.", e);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not save candidate profile data.", e);
        }
    }

    private <T> List<T> emptyIfNull(List<T> value) {
        return value != null ? value : List.of();
    }

    private String clean(String value) {
        return value != null && !value.isBlank() ? value.trim() : null;
    }
}
