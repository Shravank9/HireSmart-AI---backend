package com.hiresmart.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.AiDtos;
import com.hiresmart.entity.Candidate;
import com.hiresmart.entity.Resume;
import com.hiresmart.entity.ResumeAnalysis;
import com.hiresmart.repository.CandidateRepository;
import com.hiresmart.repository.ApplicationRepository;
import com.hiresmart.repository.ResumeAnalysisRepository;
import com.hiresmart.repository.ResumeRepository;
import com.hiresmart.service.AiResumeAnalysisService;
import com.hiresmart.service.PdfExtractionService;
import com.hiresmart.service.ResumeExtractionService;
import com.hiresmart.service.ResumeStorageService;
import io.jsonwebtoken.Claims;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ContentDisposition;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeStorageService resumeStorageService;
    private final PdfExtractionService pdfExtractionService;
    private final ResumeExtractionService resumeExtractionService;
    private final AiResumeAnalysisService aiResumeAnalysisService;
    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final CandidateRepository candidateRepository;
    private final ApplicationRepository applicationRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ResumeController(ResumeStorageService resumeStorageService,
                            PdfExtractionService pdfExtractionService,
                            ResumeExtractionService resumeExtractionService,
                            AiResumeAnalysisService aiResumeAnalysisService,
                            ResumeRepository resumeRepository,
                            ResumeAnalysisRepository resumeAnalysisRepository,
                            CandidateRepository candidateRepository,
                            ApplicationRepository applicationRepository) {
        this.resumeStorageService = resumeStorageService;
        this.pdfExtractionService = pdfExtractionService;
        this.resumeExtractionService = resumeExtractionService;
        this.aiResumeAnalysisService = aiResumeAnalysisService;
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.candidateRepository = candidateRepository;
        this.applicationRepository = applicationRepository;
    }

    /**
     * Upload resume:
     * 1. Uploads file (PDF/DOCX/DOC) to Cloudflare R2 object storage.
     * 2. Extracts text using Java libraries (PDFBox / POI / Tika).
     * 3. Dynamically extracts skills and auto-updates candidate profile.
     * 4. Runs AI/NLP resume analysis and stores results in MySQL.
     */
    @PostMapping("/upload")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<?> uploadResume(@RequestParam("file") MultipartFile file,
                                          Authentication authentication) throws IOException {
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        Candidate candidate = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found."));

        String contentType = resumeExtractionService.validateUpload(file);
        String extractedText = resumeExtractionService.extractText(file);

        ResumeStorageService.UploadResult uploadResult = resumeStorageService.uploadResume(file, candidate.getId(), contentType);

        // Auto-extract skills and sync to candidate.skillsJson
        List<String> dynamicSkills = resumeExtractionService.extractDynamicSkills(extractedText);
        if (!dynamicSkills.isEmpty()) {
            try {
                candidate.setSkillsJson(objectMapper.writeValueAsString(dynamicSkills));
                candidateRepository.save(candidate);
            } catch (JsonProcessingException ignored) {}
        }

        // Save resume metadata and storage link to MySQL
        Resume resume = new Resume();
        resume.setCandidate(candidate);
        resume.setOriginalFilename(file.getOriginalFilename());
        resume.setStorageKey(uploadResult.getStorageKey());
        resume.setStorageUrl(uploadResult.getStorageUrl());
        resume.setFileSize(file.getSize());
        resume.setContentType(contentType);
        resume.setExtractedText(extractedText);
        resume = resumeRepository.save(resume);

        // AI/NLP Resume Analysis (Gemini if key set, else Java NLP engine)
        AiDtos.ResumeAnalysisDto analysisDto = aiResumeAnalysisService.analyzeResumeText(extractedText);
        ResumeAnalysis analysis = new ResumeAnalysis();
        analysis.setResume(resume);
        analysis.setSummary(analysisDto.getSummary());
        analysis.setEducationSummary(analysisDto.getEducationSummary());
        analysis.setExperienceSummary(analysisDto.getExperienceSummary());

        try {
            analysis.setTechnicalSkills(objectMapper.writeValueAsString(analysisDto.getTechnicalSkills()));
            analysis.setSoftSkills(objectMapper.writeValueAsString(analysisDto.getSoftSkills()));
            analysis.setStrengths(objectMapper.writeValueAsString(analysisDto.getStrengths()));
            analysis.setGapsMissingInfo(objectMapper.writeValueAsString(analysisDto.getGapsMissingInfo()));
            analysis.setSuggestedImprovements(objectMapper.writeValueAsString(analysisDto.getSuggestedImprovements()));
            analysis.setPotentialJobRoles(objectMapper.writeValueAsString(analysisDto.getPotentialJobRoles()));
            analysis.setRawAiResponse(objectMapper.writeValueAsString(analysisDto));
        } catch (JsonProcessingException ignored) {}

        resumeAnalysisRepository.save(analysis);

        return ResponseEntity.ok(Map.of(
                "message", "Resume uploaded & analyzed successfully!",
                "resumeId", resume.getId(),
                "originalFilename", resume.getOriginalFilename(),
                "storageUrl", "/api/resumes/" + resume.getId() + "/download",
                "resume", toResumeResponse(resume),
                "extractedSkillsCount", dynamicSkills.size(),
                "analysis", analysisDto
        ));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<List<Map<String, Object>>> getMyResumes(Authentication authentication) {
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        Candidate candidate = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Candidate profile not found."));

        List<Map<String, Object>> resumes = new ArrayList<>();
        for (Resume resume : resumeRepository.findByCandidateIdOrderByUploadTimestampDesc(candidate.getId())) {
            resumes.add(toResumeResponse(resume));
        }
        return ResponseEntity.ok(resumes);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getResumeById(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(toResumeResponse(loadAuthorizedResume(id, authentication)));
    }

    @GetMapping("/{id}/analysis")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getResumeAnalysis(@PathVariable Long id, Authentication authentication) {
        Resume resume = loadAuthorizedResume(id, authentication);
        return ResponseEntity.ok(loadOrComputeAnalysis(resume));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<?> replaceResume(@PathVariable Long id,
                                           @RequestParam("file") MultipartFile file,
                                           Authentication authentication) throws IOException {
        Resume resume = loadAuthorizedResume(id, authentication);
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        if (!resume.getCandidate().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only replace your own resume.");
        }

        String contentType = resumeExtractionService.validateUpload(file);
        String extractedText = resumeExtractionService.extractText(file);
        String previousStorageKey = resume.getStorageKey();

        ResumeStorageService.UploadResult uploadResult =
                resumeStorageService.uploadResume(file, resume.getCandidate().getId(), contentType);

        List<String> dynamicSkills = resumeExtractionService.extractDynamicSkills(extractedText);
        if (!dynamicSkills.isEmpty()) {
            try {
                Candidate candidate = resume.getCandidate();
                candidate.setSkillsJson(objectMapper.writeValueAsString(dynamicSkills));
                candidateRepository.save(candidate);
            } catch (JsonProcessingException ignored) {}
        }

        resume.setOriginalFilename(file.getOriginalFilename());
        resume.setStorageKey(uploadResult.getStorageKey());
        resume.setStorageUrl(uploadResult.getStorageUrl());
        resume.setFileSize(file.getSize());
        resume.setContentType(contentType);
        resume.setExtractedText(extractedText);
        resume = resumeRepository.save(resume);

        resumeStorageService.deleteResumeObject(previousStorageKey);

        AiDtos.ResumeAnalysisDto analysisDto = aiResumeAnalysisService.analyzeResumeText(extractedText);
        ResumeAnalysis analysis = resumeAnalysisRepository.findByResumeId(resume.getId()).orElseGet(ResumeAnalysis::new);
        analysis.setResume(resume);
        analysis.setSummary(analysisDto.getSummary());
        analysis.setEducationSummary(analysisDto.getEducationSummary());
        analysis.setExperienceSummary(analysisDto.getExperienceSummary());
        try {
            analysis.setTechnicalSkills(objectMapper.writeValueAsString(analysisDto.getTechnicalSkills()));
            analysis.setSoftSkills(objectMapper.writeValueAsString(analysisDto.getSoftSkills()));
            analysis.setStrengths(objectMapper.writeValueAsString(analysisDto.getStrengths()));
            analysis.setGapsMissingInfo(objectMapper.writeValueAsString(analysisDto.getGapsMissingInfo()));
            analysis.setSuggestedImprovements(objectMapper.writeValueAsString(analysisDto.getSuggestedImprovements()));
            analysis.setPotentialJobRoles(objectMapper.writeValueAsString(analysisDto.getPotentialJobRoles()));
            analysis.setRawAiResponse(objectMapper.writeValueAsString(analysisDto));
        } catch (JsonProcessingException ignored) {}
        resumeAnalysisRepository.save(analysis);

        return ResponseEntity.ok(Map.of(
                "message", "Resume replaced and re-analyzed successfully!",
                "resume", toResumeResponse(resume),
                "analysis", analysisDto
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<?> deleteResume(@PathVariable Long id, Authentication authentication) {
        Resume resume = loadAuthorizedResume(id, authentication);
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        if (!resume.getCandidate().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You can only delete your own resume.");
        }
        if (applicationRepository.existsByResumeId(id)) {
            throw new IllegalStateException("This resume is linked to an existing job application and cannot be deleted. Use Replace to update the file.");
        }
        resumeAnalysisRepository.findByResumeId(id).ifPresent(resumeAnalysisRepository::delete);
        String storageKey = resume.getStorageKey();
        resumeRepository.delete(resume);
        resumeStorageService.deleteResumeObject(storageKey);
        return ResponseEntity.ok(Map.of("message", "Resume deleted successfully."));
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadResume(@PathVariable Long id,
                                                 @RequestParam(defaultValue = "false") boolean inline,
                                                 Authentication authentication) {
        Resume resume = loadAuthorizedResume(id, authentication);
        byte[] content = resumeStorageService.downloadResume(resume);
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(resume.getOriginalFilename(), StandardCharsets.UTF_8)
                .build();
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (resume.getContentType() != null && !resume.getContentType().isBlank()) {
            try {
                mediaType = MediaType.parseMediaType(resume.getContentType());
            } catch (Exception ignored) {}
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(mediaType)
                .body(content);
    }

    private Resume loadAuthorizedResume(Long resumeId, Authentication authentication) {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new IllegalArgumentException("Resume not found."));
        Claims claims = (Claims) authentication.getDetails();
        Long userId = claims.get("userId", Long.class);
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        boolean isCandidateOwner = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_CANDIDATE".equals(authority.getAuthority()))
                && resume.getCandidate().getUser().getId().equals(userId);
        boolean isRecruiterOnApplicantJob = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_RECRUITER".equals(authority.getAuthority()))
                && applicationRepository.existsByResumeIdAndRecruiterUserId(resumeId, userId);
        if (!isAdmin && !isCandidateOwner && !isRecruiterOnApplicantJob) {
            throw new AccessDeniedException("You are not allowed to view this resume.");
        }
        return resume;
    }

    private Map<String, Object> toResumeResponse(Resume resume) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", resume.getId());
        response.put("candidateId", resume.getCandidate().getId());
        response.put("originalFilename", resume.getOriginalFilename());
        response.put("storageUrl", "/api/resumes/" + resume.getId() + "/download");
        response.put("fileSize", resume.getFileSize());
        response.put("contentType", resume.getContentType());
        response.put("extractedText", resume.getExtractedText());
        response.put("uploadTimestamp", resume.getUploadTimestamp());
        return response;
    }

    private AiDtos.ResumeAnalysisDto loadOrComputeAnalysis(Resume resume) {
        var existingOpt = resumeAnalysisRepository.findByResumeId(resume.getId());
        if (existingOpt.isPresent()) {
            ResumeAnalysis existing = existingOpt.get();
            if (existing.getRawAiResponse() != null && !existing.getRawAiResponse().isBlank()) {
                try {
                    AiDtos.ResumeAnalysisDto parsed = objectMapper.readValue(
                            existing.getRawAiResponse(), AiDtos.ResumeAnalysisDto.class);
                    if (parsed.getAtsScore() == null) {
                        aiResumeAnalysisService.populateAtsMetrics(
                                parsed, resume.getExtractedText(), parsed.getTechnicalSkills());
                    }
                    return parsed;
                } catch (Exception ignored) {}
            }
        }
        return aiResumeAnalysisService.analyzeResumeText(resume.getExtractedText() != null ? resume.getExtractedText() : "");
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> handleBadRequest(RuntimeException ex) {
        return ResponseEntity.badRequest().body(Map.of(
                "error", ex.getMessage(),
                "message", ex.getMessage()
        ));
    }
}
