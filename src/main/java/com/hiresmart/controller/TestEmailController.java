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

    /**
     * POST /api/test-emails/diagnose
     * Body: { "email": "227r1a6622@cmrtc.ac.in" }
     * Synchronously tries ALL delivery methods and reports which one works/fails and why.
     */
    @PostMapping("/diagnose")
    public ResponseEntity<Map<String, Object>> diagnoseEmail(@RequestBody Map<String, String> body) {
        String email = body.getOrDefault("email", "").trim();
        if (email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
        }

        Map<String, Object> results = new LinkedHashMap<>();
        String subject = "HireSmart AI - Email Delivery Test";
        String htmlContent = "<div style='font-family: Arial; padding: 20px;'>"
                + "<h2 style='color: #1e3a5f;'>✅ HireSmart AI Email Delivery Test</h2>"
                + "<p>If you receive this email, delivery is working correctly.</p>"
                + "<p>Sent at: " + java.time.LocalDateTime.now() + "</p>"
                + "<p style='color: #888; font-size: 11px;'>— HireSmart AI Platform</p></div>";
        String textBody = "HireSmart AI - Email Delivery Test. If you receive this, delivery is working.";

        // 1. Test Gmail SMTP (port 587 STARTTLS)
        try {
            org.springframework.mail.javamail.JavaMailSender sender = 
                (org.springframework.mail.javamail.JavaMailSender) 
                org.springframework.beans.factory.BeanFactoryUtils.class.getClassLoader(); // will fail - we need the injected one
        } catch (Exception ignored) {}

        // Direct SMTP test using JavaMailSender
        try {
            jakarta.mail.internet.MimeMessage mimeMessage = ((org.springframework.mail.javamail.JavaMailSender) 
                org.springframework.context.ApplicationContext.class.getClassLoader()).createMimeMessage();
        } catch (Exception ignored) {}

        // Actually use javax.mail directly to test
        try {
            java.util.Properties props = new java.util.Properties();
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "587");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
            props.put("mail.smtp.ssl.trust", "smtp.gmail.com");
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "10000");
            props.put("mail.smtp.writetimeout", "10000");

            String smtpUser = "hiresmartai22@gmail.com";
            String smtpPass = System.getenv("SPRING_MAIL_PASSWORD");
            if (smtpPass == null || smtpPass.isBlank()) smtpPass = "wjcifjmhaolxdkhs";

            final String finalPass = smtpPass;
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(props,
                new jakarta.mail.Authenticator() {
                    @Override
                    protected jakarta.mail.PasswordAuthentication getPasswordAuthentication() {
                        return new jakarta.mail.PasswordAuthentication(smtpUser, finalPass);
                    }
                });

            jakarta.mail.internet.MimeMessage message = new jakarta.mail.internet.MimeMessage(session);
            message.setFrom(new jakarta.mail.internet.InternetAddress(smtpUser, "HireSmart AI"));
            message.setRecipients(jakarta.mail.Message.RecipientType.TO, 
                jakarta.mail.internet.InternetAddress.parse(email));
            message.setSubject(subject);
            message.setContent(htmlContent, "text/html; charset=utf-8");
            jakarta.mail.Transport.send(message);
            results.put("gmail_smtp_587", "✅ SUCCESS — Email sent via Gmail SMTP port 587");
        } catch (Exception e) {
            results.put("gmail_smtp_587", "❌ FAILED — " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        // 2. Test Gmail SMTP SSL (port 465)
        try {
            java.util.Properties props = new java.util.Properties();
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "465");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.socketFactory.port", "465");
            props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.trust", "smtp.gmail.com");
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "10000");

            String smtpUser = "hiresmartai22@gmail.com";
            String smtpPass = System.getenv("SPRING_MAIL_PASSWORD");
            if (smtpPass == null || smtpPass.isBlank()) smtpPass = "wjcifjmhaolxdkhs";

            final String finalPass = smtpPass;
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(props,
                new jakarta.mail.Authenticator() {
                    @Override
                    protected jakarta.mail.PasswordAuthentication getPasswordAuthentication() {
                        return new jakarta.mail.PasswordAuthentication(smtpUser, finalPass);
                    }
                });

            jakarta.mail.internet.MimeMessage message = new jakarta.mail.internet.MimeMessage(session);
            message.setFrom(new jakarta.mail.internet.InternetAddress(smtpUser, "HireSmart AI"));
            message.setRecipients(jakarta.mail.Message.RecipientType.TO, 
                jakarta.mail.internet.InternetAddress.parse(email));
            message.setSubject(subject + " (SSL 465)");
            message.setContent(htmlContent, "text/html; charset=utf-8");
            jakarta.mail.Transport.send(message);
            results.put("gmail_smtp_465", "✅ SUCCESS — Email sent via Gmail SMTP port 465 SSL");
        } catch (Exception e) {
            results.put("gmail_smtp_465", "❌ FAILED — " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        // 3. Test Brevo API
        String brevoKey = System.getenv("BREVO_API_KEY");
        if (brevoKey == null || brevoKey.isBlank()) {
            results.put("brevo_api", "⚠️ SKIPPED — No BREVO_API_KEY environment variable set");
        } else {
            try {
                java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
                String jsonPayload = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of(
                    "sender", Map.of("name", "HireSmart AI", "email", "hiresmartai22@gmail.com"),
                    "to", List.of(Map.of("email", email)),
                    "subject", subject + " (Brevo)",
                    "htmlContent", htmlContent
                ));
                java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                    .uri(java.net.URI.create("https://api.brevo.com/v3/smtp/email"))
                    .header("api-key", brevoKey)
                    .header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();
                java.net.http.HttpResponse<String> response = client.send(request, 
                    java.net.http.HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    results.put("brevo_api", "✅ SUCCESS — " + response.body());
                } else {
                    results.put("brevo_api", "❌ FAILED — HTTP " + response.statusCode() + ": " + response.body());
                }
            } catch (Exception e) {
                results.put("brevo_api", "❌ FAILED — " + e.getMessage());
            }
        }

        results.put("env_SPRING_MAIL_PASSWORD", System.getenv("SPRING_MAIL_PASSWORD") != null ? "SET (hidden)" : "NOT SET (using default from properties)");
        results.put("env_BREVO_API_KEY", System.getenv("BREVO_API_KEY") != null ? "SET (hidden)" : "NOT SET");

        return ResponseEntity.ok(results);
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
