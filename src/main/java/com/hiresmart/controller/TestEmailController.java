package com.hiresmart.controller;

import com.hiresmart.entity.Job;
import com.hiresmart.service.EmailNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Test-only endpoint to fire all HireSmart AI email templates to a given address.
 * Used for QA/demo verification only. Does NOT require auth.
 * Remove or restrict this endpoint after testing is complete.
 */
@RestController
@RequestMapping("/api/test-emails")
public class TestEmailController {

    private final EmailNotificationService emailNotificationService;

    public TestEmailController(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    /**
     * POST /api/test-emails/send-all
     * Body: { "email": "227r1a6622@cmrtc.ac.in", "name": "Test User" }
     * Sends every email type as a sample to the given address.
     */
    @PostMapping("/send-all")
    public ResponseEntity<Map<String, Object>> sendAllEmails(@RequestBody Map<String, String> body) {
        String email = body.getOrDefault("email", "").trim();
        String name  = body.getOrDefault("name", "Test Candidate").trim();

        if (email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
        }

        Map<String, Object> results = new LinkedHashMap<>();
        int sent = 0;
        int failed = 0;

        // ── 1. Registration OTP ──────────────────────────────────────────────
        try {
            emailNotificationService.sendRegistrationOtp(email, name, "482917");
            results.put("1_registration_otp", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("1_registration_otp", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 2. Welcome / Account Verified Email (CANDIDATE) ──────────────────
        try {
            emailNotificationService.sendWelcomeEmail(email, name, "CANDIDATE");
            results.put("2_welcome_email_candidate", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("2_welcome_email_candidate", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 3. Welcome / Account Verified Email (RECRUITER) ──────────────────
        try {
            emailNotificationService.sendWelcomeEmail(email, name, "RECRUITER");
            results.put("3_welcome_email_recruiter", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("3_welcome_email_recruiter", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 4. Login OTP ─────────────────────────────────────────────────────
        try {
            emailNotificationService.sendLoginOtp(email, name, "739104");
            results.put("4_login_otp", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("4_login_otp", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 5. Login Security Alert ──────────────────────────────────────────
        try {
            emailNotificationService.sendLoginSecurityAlert(
                email, name,
                "Windows 11 / Chrome 130",
                "Windows 11",
                "Chrome 130.0.6723.117",
                "157.48.214.88"
            );
            results.put("5_login_security_alert", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("5_login_security_alert", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 6. Profile Updated Alert ─────────────────────────────────────────
        try {
            emailNotificationService.sendProfileUpdatedAlert(
                email, name,
                Arrays.asList("Full Name", "Phone Number", "Skills", "Education"),
                "Windows 11 / Chrome",
                "Windows 11",
                "Chrome 130",
                "157.48.214.88"
            );
            results.put("6_profile_updated_alert", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("6_profile_updated_alert", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 7. Password Reset OTP ────────────────────────────────────────────
        try {
            emailNotificationService.sendPasswordResetOtp(email, name, "651823");
            results.put("7_password_reset_otp", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("7_password_reset_otp", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 8. Job Vacancy Alert (candidate notification when job is approved) ─
        try {
            Job sampleJob = buildSampleJob();
            List<String> matchedSkills = Arrays.asList("Java", "Spring Boot", "MySQL", "REST APIs");
            emailNotificationService.sendJobVacancyAlert(email, name, sampleJob, 87, matchedSkills);
            results.put("8_job_vacancy_alert", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("8_job_vacancy_alert", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 9. Application Status Update ─────────────────────────────────────
        try {
            emailNotificationService.sendApplicationStatusUpdate(
                email, name, "Java Backend Developer at Vcube Software Solutions", "SHORTLISTED"
            );
            results.put("9_application_status_shortlisted", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("9_application_status_shortlisted", "❌ " + e.getMessage());
            failed++;
        }

        sleep(1200);

        // ── 10. Interview Invitation ─────────────────────────────────────────
        try {
            emailNotificationService.sendInterviewInvitation(
                email, name,
                "Java Backend Developer",
                "2026-12-05T10:30:00",
                "https://meet.google.com/sample-link-xyz"
            );
            results.put("10_interview_invitation", "✅ Sent");
            sent++;
        } catch (Exception e) {
            results.put("10_interview_invitation", "❌ " + e.getMessage());
            failed++;
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("summary", sent + " emails sent, " + failed + " failed");
        response.put("sentTo", email);
        response.put("from", "hiresmartai22@gmail.com (HireSmart AI)");
        response.put("emails", results);
        return ResponseEntity.ok(response);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private Job buildSampleJob() {
        Job job = new Job();
        job.setTitle("Java Backend Developer");
        job.setLocation("Hyderabad, Telangana");
        job.setEmploymentType("FULL_TIME");
        job.setExperienceLevel("Fresher / Entry Level (0-1 yrs)");
        job.setMinSalary(BigDecimal.valueOf(300000));
        job.setMaxSalary(BigDecimal.valueOf(600000));
        job.setCurrency("INR");
        job.setVacanciesCount(10);
        job.setRequiredSkills("[\"Java\",\"Spring Boot\",\"MySQL\",\"REST APIs\",\"Docker\"]");
        // Attach sample company inline
        com.hiresmart.entity.Company co = new com.hiresmart.entity.Company();
        co.setName("Vcube Software Solutions");
        job.setCompany(co);
        return job;
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
