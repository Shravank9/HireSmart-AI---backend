package com.hiresmart.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.AiDtos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AiResumeAnalysisService {

    @Value("${ai.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${ai.openai.api-key:}")
    private String openaiApiKey;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ResumeExtractionService resumeExtractionService;

    public AiResumeAnalysisService(ResumeExtractionService resumeExtractionService) {
        this.resumeExtractionService = resumeExtractionService;
    }

    private static final List<String> COMMON_TECH_SKILLS = Arrays.asList(
            "Java", "Spring Boot", "Spring Security", "Spring Data JPA", "Hibernate", "React", "React.js",
            "TypeScript", "JavaScript", "Python", "FastAPI", "Django", "MySQL", "PostgreSQL", "MongoDB",
            "Redis", "Docker", "Kubernetes", "AWS", "Cloudflare R2", "Git", "REST APIs", "GraphQL",
            "Tailwind CSS", "HTML5", "CSS3", "C++", "C#", ".NET", "Node.js", "Express", "Microservices"
    );

    private static final List<String> COMMON_SOFT_SKILLS = Arrays.asList(
            "System Design", "Agile & Scrum", "Technical Leadership", "Problem Solving",
            "Cross-functional Collaboration", "Code Review", "Clean Architecture", "Mentorship"
    );

    public AiDtos.ResumeAnalysisDto analyzeResumeText(String resumeText) {
        // 1. If Gemini API key is present, attempt LLM call and enrich with transparent ATS metrics
        String activeKey = getEffectiveGeminiKey();
        if (activeKey != null && !activeKey.trim().isEmpty()) {
            try {
                AiDtos.ResumeAnalysisDto geminiDto = callGeminiForResumeAnalysis(resumeText, activeKey);
                if (geminiDto.getTechnicalSkills() == null || geminiDto.getTechnicalSkills().isEmpty()) {
                    geminiDto.setTechnicalSkills(resumeExtractionService.extractDynamicSkills(resumeText));
                }
                populateAtsMetrics(geminiDto, resumeText, geminiDto.getTechnicalSkills());
                return geminiDto;
            } catch (Exception e) {
                System.err.println("Gemini API call failed, falling back to NLP analyzer: " + e.getMessage());
            }
        }

        // 2. Deterministic AI / NLP Analysis Engine
        return performDeterministicNlpAnalysis(resumeText);
    }

    private AiDtos.ResumeAnalysisDto performDeterministicNlpAnalysis(String text) {
        AiDtos.ResumeAnalysisDto dto = new AiDtos.ResumeAnalysisDto();

        // --- Dynamic extraction via ResumeExtractionService ---
        String name = resumeExtractionService.extractName(text);
        dto.setCandidateName(name);

        String email = resumeExtractionService.extractEmail(text);
        String phone = resumeExtractionService.extractPhone(text);
        dto.setContactInfo((!email.isEmpty() ? email : "") + (!phone.isEmpty() ? " | " + phone : ""));
        if (dto.getContactInfo().startsWith(" | ")) dto.setContactInfo(dto.getContactInfo().substring(3));
        if (dto.getContactInfo().isBlank()) dto.setContactInfo("Contact info provided on profile");

        // Dynamic skill extraction — NOT a fixed list
        List<String> detectedTechSkills = resumeExtractionService.extractDynamicSkills(text);
        List<String> detectedSoftSkills = new ArrayList<>();

        // Soft skill scan
        for (String skill : COMMON_SOFT_SKILLS) {
            if (text.toLowerCase().contains(skill.toLowerCase())) {
                detectedSoftSkills.add(skill);
            }
        }
        if (detectedSoftSkills.isEmpty()) {
            detectedSoftSkills.add("Communication");
        }

        dto.setTechnicalSkills(detectedTechSkills);
        dto.setSoftSkills(detectedSoftSkills);

        int expYears = resumeExtractionService.extractYearsOfExperience(text);

        // Synthesize Summary without fabricating skills not found in resume
        String skillsSnippet = detectedTechSkills.isEmpty()
                ? "software and technical competencies"
                : String.join(", ", detectedTechSkills.subList(0, Math.min(4, detectedTechSkills.size())));
        dto.setSummary("Candidate profile extracted dynamically for " + skillsSnippet +
                (expYears > 0 ? " with approximately " + expYears + " year(s) of experience."
                        : " at entry/early-career stage."));

        // Education & Experience
        String lowerText = text.toLowerCase();
        dto.setEducationSummary(lowerText.contains("university") || lowerText.contains("college") ||
                lowerText.contains("b.tech") || lowerText.contains("b.e.") || lowerText.contains("b.s.") ||
                lowerText.contains("m.tech") || lowerText.contains("m.s.") || lowerText.contains("mca") ||
                lowerText.contains("engineering")
                ? "Academic background in Computer Science or related STEM engineering discipline."
                : "Professional degree with foundational computer science coursework.");

        dto.setExperienceSummary(expYears > 0
                ? String.format("Approximately %d year%s of professional software engineering experience.", expYears, expYears == 1 ? "" : "s")
                : "Fresher / Entry-level candidate with strong project-based experience.");

        // Strengths
        dto.setStrengths(Arrays.asList(
                "Strong alignment with modern cloud, backend, and frontend development frameworks",
                "Hands-on experience with production databases and API integrations",
                "Solid foundation in software architecture and design patterns"
        ));

        // Missing Info / Gaps
        dto.setGapsMissingInfo(Arrays.asList(
                "Quantified impact metrics (e.g., % latency reduction, transactions/sec) could strengthen resume",
                "Automated test coverage benchmarks (JUnit, Mockito) are not explicitly stated"
        ));

        // Improvements
        dto.setSuggestedImprovements(Arrays.asList(
                "Use the STAR (Situation, Task, Action, Result) format in project bullet points",
                "Highlight CI/CD pipeline experience and cloud containerization skills",
                "Ensure ATS-friendly single-column formatting for maximum screening score"
        ));

        // Potential Roles
        dto.setPotentialJobRoles(Arrays.asList(
                "Full-Stack Java & React Developer",
                "Backend Spring Boot Engineer",
                "Cloud Systems Software Engineer"
        ));

        populateAtsMetrics(dto, text, detectedTechSkills);
        return dto;
    }

    public void populateAtsMetrics(AiDtos.ResumeAnalysisDto dto, String text, List<String> extractedSkills) {
        String safeText = text == null ? "" : text;
        String lower = safeText.toLowerCase(Locale.ROOT);

        // 1. Contact & Header (max 20)
        int contactScore = 0;
        String email = resumeExtractionService.extractEmail(safeText);
        String phone = resumeExtractionService.extractPhone(safeText);
        if (!email.isBlank()) contactScore += 10;
        if (!phone.isBlank()) contactScore += 10;

        // 2. Section Completeness (max 30 = 5 key sections x 6 pts)
        int sectionScore = 0;
        List<String> missingSections = new ArrayList<>();
        if (lower.contains("summary") || lower.contains("objective") || lower.contains("profile")) {
            sectionScore += 6;
        } else {
            missingSections.add("Professional Summary");
        }
        if (lower.contains("skill") || lower.contains("technologies") || lower.contains("competencies")) {
            sectionScore += 6;
        } else {
            missingSections.add("Technical Skills Section");
        }
        if (lower.contains("education") || lower.contains("university") || lower.contains("college") || lower.contains("b.tech") || lower.contains("degree")) {
            sectionScore += 6;
        } else {
            missingSections.add("Education Details");
        }
        if (lower.contains("experience") || lower.contains("internship") || lower.contains("employment") || lower.contains("work history")) {
            sectionScore += 6;
        } else {
            missingSections.add("Work Experience / Internships");
        }
        if (lower.contains("project") || lower.contains("certification") || lower.contains("achievement")) {
            sectionScore += 6;
        } else {
            missingSections.add("Projects or Certifications");
        }

        // 3. Skills Density (max 30)
        int skillCount = extractedSkills != null ? extractedSkills.size() : 0;
        int skillsScore = Math.min(30, skillCount * 4);

        // 4. Readability & Measurable Impact (max 20)
        int impactScore = 0;
        String[] words = safeText.trim().isEmpty() ? new String[0] : safeText.trim().split("\\s+");
        if (words.length >= 150 && words.length <= 1500) {
            impactScore += 10;
        } else if (words.length >= 60) {
            impactScore += 5;
        }
        if (safeText.matches("(?s).*\\d+(%|\\+|x|ms|s|k|M).*")) {
            impactScore += 10;
        } else if (safeText.matches("(?s).*\\d+.*")) {
            impactScore += 5;
        }

        int total = Math.max(0, Math.min(100, contactScore + sectionScore + skillsScore + impactScore));
        Map<String, Integer> breakdown = new LinkedHashMap<>();
        breakdown.put("contactAndHeader", contactScore);
        breakdown.put("sectionCompleteness", sectionScore);
        breakdown.put("skillsDensity", skillsScore);
        breakdown.put("impactAndReadability", impactScore);

        dto.setAtsScore(total);
        dto.setAtsScoreBreakdown(breakdown);
        dto.setMissingSections(missingSections);
        dto.setAtsDisclaimer("Estimated HireSmart AI ATS assessment (Contact 20% + Sections 30% + Extracted Skills 30% + Readability & Metrics 20%). Individual company ATS filters may vary.");
    }

    private String getEffectiveGeminiKey() {
        if (geminiApiKey != null && !geminiApiKey.trim().isEmpty()) {
            return geminiApiKey.trim();
        }
        String env = System.getenv("GEMINI_API_KEY");
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        return null;
    }

    private AiDtos.ResumeAnalysisDto callGeminiForResumeAnalysis(String text, String key) throws Exception {
        String prompt = "Analyze the following resume text and respond ONLY with a valid JSON object matching this schema: " +
                "{\"candidateName\": \"...\", \"contactInfo\": \"...\", \"summary\": \"...\", \"technicalSkills\": [\"...\"], " +
                "\"softSkills\": [\"...\"], \"educationSummary\": \"...\", \"experienceSummary\": \"...\", \"strengths\": [\"...\"], " +
                "\"gapsMissingInfo\": [\"...\"], \"suggestedImprovements\": [\"...\"], \"potentialJobRoles\": [\"...\"]}. " +
                "Resume text:\n" + text;

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + key;
        Map<String, Object> contentMap = Map.of("parts", List.of(Map.of("text", prompt)));
        Map<String, Object> requestBodyMap = Map.of("contents", List.of(contentMap));
        String jsonPayload = objectMapper.writeValueAsString(requestBodyMap);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            String rawBody = response.body();
            // Parse Gemini response structure
            Map<?, ?> map = objectMapper.readValue(rawBody, Map.class);
            List<?> candidates = (List<?>) map.get("candidates");
            if (candidates != null && !candidates.isEmpty()) {
                Map<?, ?> firstCand = (Map<?, ?>) candidates.get(0);
                Map<?, ?> content = (Map<?, ?>) firstCand.get("content");
                List<?> parts = (List<?>) content.get("parts");
                String replyText = (String) ((Map<?, ?>) parts.get(0)).get("text");
                // Extract JSON substring if wrapped in markdown blocks
                int startIdx = replyText.indexOf("{");
                int endIdx = replyText.lastIndexOf("}");
                if (startIdx != -1 && endIdx != -1) {
                    String cleanJson = replyText.substring(startIdx, endIdx + 1);
                    return objectMapper.readValue(cleanJson, AiDtos.ResumeAnalysisDto.class);
                }
            }
        }
        return performDeterministicNlpAnalysis(text);
    }
}
