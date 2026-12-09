package com.hiresmart.service;

import com.hiresmart.dto.AiDtos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiResumeAnalysisServiceTest {

    private final ResumeExtractionService extractionService = new ResumeExtractionService();
    private final AiResumeAnalysisService analysisService = new AiResumeAnalysisService(extractionService);

    @Test
    void doesNotFabricateSkillsWhenResumeTextHasNoTechKeywords() {
        AiDtos.ResumeAnalysisDto result = analysisService.analyzeResumeText(
                "Summary\nHardworking professional looking for opportunities in customer operations.\nEducation\nBachelor of Commerce");

        assertNotNull(result.getTechnicalSkills());
        assertTrue(result.getTechnicalSkills().isEmpty(), "Expected no fabricated technical skills");
        assertNotNull(result.getAtsScore());
        assertTrue(result.getAtsScore() >= 0 && result.getAtsScore() <= 100);
        assertNotNull(result.getMissingSections());
        assertTrue(result.getMissingSections().contains("Technical Skills Section"));
        assertNotNull(result.getAtsDisclaimer());
    }

    @Test
    void awardsHigherAtsScoreForCompleteStructuredResume() {
        String structured = """
                John Doe
                john.doe@example.com | +91 9876543210
                Professional Summary
                Backend Java engineer with 3 years of experience building Spring Boot and React.js systems.
                Technical Skills
                Java, Spring Boot, MySQL, React.js, Docker, AWS, Git
                Work Experience
                Software Engineer — Built REST APIs handling 10k requests/sec with 35% faster response times.
                Education
                B.Tech in Computer Science Engineering, 2022
                Projects
                HireSmart AI recruitment workflow platform with automated PDF extraction.
                """;
        AiDtos.ResumeAnalysisDto result = analysisService.analyzeResumeText(structured);

        assertTrue(result.getAtsScore() >= 75, "Expected ATS score >= 75 for well-structured resume, got " + result.getAtsScore());
        assertEquals(20, result.getAtsScoreBreakdown().get("contactAndHeader"));
        assertEquals(30, result.getAtsScoreBreakdown().get("sectionCompleteness"));
        assertTrue(result.getMissingSections().isEmpty());
    }
}
