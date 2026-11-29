package com.hiresmart.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.entity.Job;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class EmailNotificationService {

    @Nullable
    private final JavaMailSender mailSender;
    private final ObjectMapper objectMapper;

    @Value("${spring.mail.from:${spring.mail.username:hiresmartai22@gmail.com}}")
    private String fromEmail;

    @Value("${spring.mail.from-name:HireSmart AI}")
    private String fromName;

    @Value("${spring.mail.password:${SPRING_MAIL_PASSWORD:wjcifjmhaolxdkhs}}")
    private String mailPassword;

    @Value("${brevo.api-key:${BREVO_API_KEY:}}")
    private String brevoApiKey;

    public EmailNotificationService(@Autowired(required = false) @Nullable JavaMailSender mailSender,
            @Autowired(required = false) @Nullable ObjectMapper objectMapper) {
        this.mailSender = mailSender;
        this.objectMapper = (objectMapper != null) ? objectMapper : new ObjectMapper();
    }

    @Async
    public void sendRegistrationOtp(String toEmail, String fullName, String otpCode) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String subject = "HireSmart AI - Account Verification Code";
        String textBody = "Hi " + greetingName
                + ",\n\nWelcome to HireSmart AI!\n\nYour 6-digit account verification code is: " + otpCode +
                "\n\nThis code expires in 15 minutes. Please enter it to activate your account.\n\n" +
                "Security Notice: Do not share this OTP with anyone.\n\nBest regards,\nHireSmart AI Team";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 560px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #2563eb, #7c3aed, #db2777);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 16px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 26px; font-weight: 800; color: #1e293b; letter-spacing: -0.5px;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Next-Gen Talent Acquisition & AI Matching</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 10px 36px 32px;\">"
                + "<div style=\"background-color: #eff6ff; border: 1px solid #bfdbfe; border-radius: 9999px; padding: 6px 14px; margin-bottom: 20px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #1d4ed8; text-transform: uppercase; letter-spacing: 0.8px;\">🔐 Registration Verification</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 12px; font-size: 19px; font-weight: 700; color: #0f172a;\">Hi "
                + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 20px; font-size: 14px; line-height: 1.6; color: #334155;\">"
                + "Thank you for joining <strong>HireSmart AI</strong>. To activate your account and access your dashboard, please use your one-time verification code below:"
                + "</p>"
                + "<div style=\"background: linear-gradient(135deg, #eff6ff, #f5f3ff); border: 2px dashed #93c5fd; border-radius: 16px; padding: 24px; text-align: center; margin: 24px 0;\">"
                + "<div style=\"font-size: 11px; font-weight: 700; color: #64748b; text-transform: uppercase; letter-spacing: 1.2px; margin-bottom: 8px;\">Verification Code (OTP)</div>"
                + "<div style=\"font-size: 38px; font-weight: 800; letter-spacing: 10px; color: #1d4ed8; font-family: 'SF Mono', Consolas, Monaco, monospace; text-align: center;\">"
                + otpCode + "</div>"
                + "<div style=\"margin-top: 10px; font-size: 12px; font-weight: 600; color: #475569;\">⏱️ Valid for <strong>15 minutes</strong></div>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #64748b;\">Enter this code on the activation screen to finish setting up your account.</p>"
                + "<div style=\"background-color: #fffbeb; border-left: 4px solid #f59e0b; padding: 12px 16px; border-radius: 8px; margin-top: 24px;\">"
                + "<p style=\"margin: 0; font-size: 12px; color: #92400e; line-height: 1.5;\"><strong>Security Reminder:</strong> Never share this code with anyone. HireSmart AI representatives will never ask for your verification code.</p>"
                + "</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 24px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 6px; font-size: 12px; color: #94a3b8;\">Sent securely by HireSmart AI Platform</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        System.out.println("==================================================");
        System.out.println("[REGISTRATION OTP] Code: " + otpCode + " for: " + toEmail + " (" + greetingName + ")");
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendProfileUpdatedAlert(String toEmail, String fullName, List<String> updatedFields, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Personal Computer / Smartphone";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔔 HireSmart AI — Security Notification: Profile Details Updated";

        StringBuilder fieldsList = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                fieldsList.append("• ").append(f).append("\n");
            }
        } else {
            fieldsList.append("• Personal information & educational credentials\n");
        }

        StringBuilder htmlBadges = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ").append(f).append("</span> ");
            }
        } else {
            htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Profile Information</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "This is a security notification to confirm that your HireSmart AI profile details were successfully updated.\n\n"
                + "Updated Sections:\n" + fieldsList.toString() + "\n"
                + "Session Details:\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Web Client: " + cleanBrowser + "\n"
                + "• Client IP: " + cleanIp + "\n"
                + "• Timestamp: " + timestamp + "\n\n"
                + "If you made these changes, no further action is needed.\n\n"
                + "Best regards,\nHireSmart AI Platform Security";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #2563eb);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Account Notifications</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #166534; text-transform: uppercase; letter-spacing: 0.8px;\">✓ Profile Updated</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "Your <strong>HireSmart AI</strong> profile was updated successfully. The following sections were modified:"
                + "</p>"
                + "<div style=\"margin-bottom: 20px;\">" + htmlBadges.toString() + "</div>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; color: #64748b; line-height: 1.5;\">"
                + "If you made these changes, you can safely disregard this email. If you did not update your profile, please review your account immediately."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendRegistrationOtp(String toEmail, String otpCode) {
        sendRegistrationOtp(toEmail, null, otpCode);
    }

    @Async
    public void sendPasswordResetOtp(String toEmail, String fullName, String otpCode) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String subject = "HireSmart AI - Password Reset Request";
        String textBody = "Hi " + greetingName
                + ",\n\nWe received a request to reset your password on HireSmart AI.\n\nYour reset code is: " + otpCode
                +
                "\n\nThis code expires in 15 minutes. If you did not make this request, please ignore this email.\n\nBest regards,\nHireSmart AI Team";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 560px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #f59e0b, #ef4444, #db2777);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 16px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 26px; font-weight: 800; color: #1e293b; letter-spacing: -0.5px;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Next-Gen Talent Acquisition & Verification</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 10px 36px 32px;\">"
                + "<div style=\"background-color: #fff1f2; border: 1px solid #fecdd3; border-radius: 9999px; padding: 6px 14px; margin-bottom: 20px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #e11d48; text-transform: uppercase; letter-spacing: 0.8px;\">🔑 Password Reset Request</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 12px; font-size: 19px; font-weight: 700; color: #0f172a;\">Hi "
                + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 20px; font-size: 14px; line-height: 1.6; color: #334155;\">"
                + "We received a request to reset your password for your <strong>HireSmart AI</strong> account. Please use your verification code below:"
                + "</p>"
                + "<div style=\"background: linear-gradient(135deg, #fff7ed, #fff1f2); border: 2px dashed #fca5a5; border-radius: 16px; padding: 24px; text-align: center; margin: 24px 0;\">"
                + "<div style=\"font-size: 11px; font-weight: 700; color: #64748b; text-transform: uppercase; letter-spacing: 1.2px; margin-bottom: 8px;\">Reset Code (OTP)</div>"
                + "<div style=\"font-size: 38px; font-weight: 800; letter-spacing: 10px; color: #e11d48; font-family: 'SF Mono', Consolas, Monaco, monospace; text-align: center;\">"
                + otpCode + "</div>"
                + "<div style=\"margin-top: 10px; font-size: 12px; font-weight: 600; color: #475569;\">⏱️ Valid for <strong>15 minutes</strong></div>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #64748b;\">If you did not request a password reset, you can safely ignore this email. Your password will remain unchanged.</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 24px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 6px; font-size: 12px; color: #94a3b8;\">Sent securely by HireSmart AI Platform</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        System.out.println("==================================================");
        System.out.println("[PASSWORD RESET OTP] Code: " + otpCode + " for: " + toEmail + " (" + greetingName + ")");
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendProfileUpdatedAlert(String toEmail, String fullName, List<String> updatedFields, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Personal Computer / Smartphone";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔔 HireSmart AI — Security Notification: Profile Details Updated";

        StringBuilder fieldsList = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                fieldsList.append("• ").append(f).append("\n");
            }
        } else {
            fieldsList.append("• Personal information & educational credentials\n");
        }

        StringBuilder htmlBadges = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ").append(f).append("</span> ");
            }
        } else {
            htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Profile Information</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "This is a security notification to confirm that your HireSmart AI profile details were successfully updated.\n\n"
                + "Updated Sections:\n" + fieldsList.toString() + "\n"
                + "Session Details:\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Web Client: " + cleanBrowser + "\n"
                + "• Client IP: " + cleanIp + "\n"
                + "• Timestamp: " + timestamp + "\n\n"
                + "If you made these changes, no further action is needed.\n\n"
                + "Best regards,\nHireSmart AI Platform Security";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #2563eb);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Account Notifications</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #166534; text-transform: uppercase; letter-spacing: 0.8px;\">✓ Profile Updated</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "Your <strong>HireSmart AI</strong> profile was updated successfully. The following sections were modified:"
                + "</p>"
                + "<div style=\"margin-bottom: 20px;\">" + htmlBadges.toString() + "</div>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; color: #64748b; line-height: 1.5;\">"
                + "If you made these changes, you can safely disregard this email. If you did not update your profile, please review your account immediately."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendLoginOtp(String toEmail, String fullName, String otpCode) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String subject = "HireSmart AI - Login Verification";
        String textBody = "Hi " + greetingName + ",\n\nYour 6-digit login verification code for HireSmart AI is: "
                + otpCode +
                "\n\nThis code expires in 15 minutes. Enter this code to sign in to your dashboard.\n\n" +
                "Security Notice: Never share this OTP with anyone.\n\nBest regards,\nHireSmart AI Team";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 560px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #3b82f6, #6366f1, #8b5cf6);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 16px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 26px; font-weight: 800; color: #1e293b; letter-spacing: -0.5px;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Secure Passwordless Sign-In</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 10px 36px 32px;\">"
                + "<div style=\"background-color: #eff6ff; border: 1px solid #bfdbfe; border-radius: 9999px; padding: 6px 14px; margin-bottom: 20px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #1d4ed8; text-transform: uppercase; letter-spacing: 0.8px;\">🔐 Instant Login Verification</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 12px; font-size: 19px; font-weight: 700; color: #0f172a;\">Hi "
                + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 20px; font-size: 14px; line-height: 1.6; color: #334155;\">"
                + "We received a login request for your <strong>HireSmart AI</strong> account. Please use the 6-digit one-time password below to authenticate:"
                + "</p>"
                + "<div style=\"background: linear-gradient(135deg, #eff6ff, #eef2ff); border: 2px dashed #818cf8; border-radius: 16px; padding: 24px; text-align: center; margin: 24px 0;\">"
                + "<div style=\"font-size: 11px; font-weight: 700; color: #64748b; text-transform: uppercase; letter-spacing: 1.2px; margin-bottom: 8px;\">Login Passcode (OTP)</div>"
                + "<div style=\"font-size: 38px; font-weight: 800; letter-spacing: 10px; color: #4338ca; font-family: 'SF Mono', Consolas, Monaco, monospace; text-align: center;\">"
                + otpCode + "</div>"
                + "<div style=\"margin-top: 10px; font-size: 12px; font-weight: 600; color: #475569;\">⏱️ Valid for <strong>15 minutes</strong></div>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #64748b;\">Enter this code on the sign-in screen to instantly access your workspace without typing a password.</p>"
                + "<div style=\"background-color: #fffbeb; border-left: 4px solid #f59e0b; padding: 12px 16px; border-radius: 8px; margin-top: 24px;\">"
                + "<p style=\"margin: 0; font-size: 12px; color: #92400e; line-height: 1.5;\"><strong>Security Tip:</strong> If you did not initiate this login request, change your password immediately or contact our support team.</p>"
                + "</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 24px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 6px; font-size: 12px; color: #94a3b8;\">Sent securely by HireSmart AI Platform</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        System.out.println("==================================================");
        System.out.println("[LOGIN OTP] Code: " + otpCode + " for: " + toEmail + " (" + greetingName + ")");
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendProfileUpdatedAlert(String toEmail, String fullName, List<String> updatedFields, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Personal Computer / Smartphone";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔔 HireSmart AI — Security Notification: Profile Details Updated";

        StringBuilder fieldsList = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                fieldsList.append("• ").append(f).append("\n");
            }
        } else {
            fieldsList.append("• Personal information & educational credentials\n");
        }

        StringBuilder htmlBadges = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ").append(f).append("</span> ");
            }
        } else {
            htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Profile Information</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "This is a security notification to confirm that your HireSmart AI profile details were successfully updated.\n\n"
                + "Updated Sections:\n" + fieldsList.toString() + "\n"
                + "Session Details:\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Web Client: " + cleanBrowser + "\n"
                + "• Client IP: " + cleanIp + "\n"
                + "• Timestamp: " + timestamp + "\n\n"
                + "If you made these changes, no further action is needed.\n\n"
                + "Best regards,\nHireSmart AI Platform Security";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #2563eb);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Account Notifications</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #166534; text-transform: uppercase; letter-spacing: 0.8px;\">✓ Profile Updated</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "Your <strong>HireSmart AI</strong> profile was updated successfully. The following sections were modified:"
                + "</p>"
                + "<div style=\"margin-bottom: 20px;\">" + htmlBadges.toString() + "</div>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; color: #64748b; line-height: 1.5;\">"
                + "If you made these changes, you can safely disregard this email. If you did not update your profile, please review your account immediately."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendLoginOtp(String toEmail, String otpCode) {
        sendLoginOtp(toEmail, null, otpCode);
    }

    @Async
    public void sendPasswordResetOtp(String toEmail, String otpCode) {
        sendPasswordResetOtp(toEmail, null, otpCode);
    }

    @Async
    public void sendWelcomeEmail(String toEmail, String fullName, String role) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String normalizedRole = (role != null) ? role.toUpperCase() : "CANDIDATE";
        String subject = "🎉 Welcome to HireSmart AI, " + greetingName + "! Your account is active";

        String feature2Title = normalizedRole.equals("RECRUITER") ? "Post Job Openings" : "Upload Your Resume";
        String feature2Desc = normalizedRole.equals("RECRUITER") ? "Publish vacancies and configure AI scoring rubrics."
                : "Get instant AI parsing, match scores, and skill suggestions.";
        String feature3Title = normalizedRole.equals("RECRUITER") ? "Review Pre-Vetted Candidates"
                : "Explore Matched Jobs";
        String feature3Desc = normalizedRole.equals("RECRUITER")
                ? "Access ranking analytics and schedule video interviews."
                : "Apply with 1-click and practice with AI mock interviews.";

        String textBody = "Hi " + greetingName + ",\n\nWelcome to HireSmart AI!\n\nYour " + normalizedRole +
                " account is now officially verified and activated.\n\nYou can access your dashboard at: https://frontend-seven-gamma-txc7puwr8y.vercel.app\n\n"
                +
                "Best regards,\nThe HireSmart AI Team";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 560px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #3b82f6);\"></td></tr>"
                + "<tr><td style=\"padding: 36px 36px 16px; text-align: center;\">"
                + "<div style=\"font-size: 36px; line-height: 1; margin-bottom: 12px;\">🎉</div>"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a; letter-spacing: -0.5px;\">Welcome to HireSmart AI!</h1>"
                + "<p style=\"margin: 6px 0 0; font-size: 14px; color: #64748b;\">Your " + normalizedRole.toLowerCase()
                + " account is verified & ready.</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 10px 36px 32px;\">"
                + "<h2 style=\"margin: 0 0 12px; font-size: 18px; font-weight: 700; color: #1e293b;\">Hi "
                + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 20px; font-size: 14px; line-height: 1.6; color: #475569;\">"
                + "Congratulations! Your <strong>" + normalizedRole
                + "</strong> account has been successfully verified. You now have full access to our intelligent hiring and career acceleration platform."
                + "</p>"
                + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 14px; padding: 20px; margin-bottom: 24px;\">"
                + "<h3 style=\"margin: 0 0 14px; font-size: 13px; font-weight: 700; color: #1e293b; text-transform: uppercase; letter-spacing: 0.6px;\">🚀 Next Steps for You:</h3>"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\">"
                + "<tr><td width=\"28\" valign=\"top\" style=\"font-size: 16px; padding: 6px 0;\">1️⃣</td><td style=\"padding: 6px 0; font-size: 13px; color: #334155; line-height: 1.5;\"><strong>Complete Your Profile:</strong> Fill out your skills, education, and domain interests.</td></tr>"
                + "<tr><td width=\"28\" valign=\"top\" style=\"font-size: 16px; padding: 6px 0;\">2️⃣</td><td style=\"padding: 6px 0; font-size: 13px; color: #334155; line-height: 1.5;\"><strong>"
                + feature2Title + ":</strong> " + feature2Desc + "</td></tr>"
                + "<tr><td width=\"28\" valign=\"top\" style=\"font-size: 16px; padding: 6px 0;\">3️⃣</td><td style=\"padding: 6px 0; font-size: 13px; color: #334155; line-height: 1.5;\"><strong>"
                + feature3Title + ":</strong> " + feature3Desc + "</td></tr>"
                + "</table></div>"
                + "<div style=\"text-align: center; margin: 28px 0 16px;\">"
                + "<a href=\"https://frontend-seven-gamma-txc7puwr8y.vercel.app\" style=\"display: inline-block; background: linear-gradient(135deg, #2563eb, #1d4ed8); color: #ffffff; font-weight: 700; font-size: 14px; padding: 14px 34px; border-radius: 12px; text-decoration: none; box-shadow: 0 4px 14px rgba(37, 99, 235, 0.35);\">"
                + "Launch HireSmart AI Dashboard &rarr;"
                + "</a></div>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 24px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 6px; font-size: 12px; color: #94a3b8;\">Sent with care by HireSmart AI Team</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        System.out.println("==================================================");
        System.out.println("[WELCOME EMAIL DISPATCH] Sent to: " + toEmail + " (" + greetingName + ")");
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendProfileUpdatedAlert(String toEmail, String fullName, List<String> updatedFields, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Personal Computer / Smartphone";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔔 HireSmart AI — Security Notification: Profile Details Updated";

        StringBuilder fieldsList = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                fieldsList.append("• ").append(f).append("\n");
            }
        } else {
            fieldsList.append("• Personal information & educational credentials\n");
        }

        StringBuilder htmlBadges = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ").append(f).append("</span> ");
            }
        } else {
            htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Profile Information</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "This is a security notification to confirm that your HireSmart AI profile details were successfully updated.\n\n"
                + "Updated Sections:\n" + fieldsList.toString() + "\n"
                + "Session Details:\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Web Client: " + cleanBrowser + "\n"
                + "• Client IP: " + cleanIp + "\n"
                + "• Timestamp: " + timestamp + "\n\n"
                + "If you made these changes, no further action is needed.\n\n"
                + "Best regards,\nHireSmart AI Platform Security";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #2563eb);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Account Notifications</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #166534; text-transform: uppercase; letter-spacing: 0.8px;\">✓ Profile Updated</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "Your <strong>HireSmart AI</strong> profile was updated successfully. The following sections were modified:"
                + "</p>"
                + "<div style=\"margin-bottom: 20px;\">" + htmlBadges.toString() + "</div>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; color: #64748b; line-height: 1.5;\">"
                + "If you made these changes, you can safely disregard this email. If you did not update your profile, please review your account immediately."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendInterviewInvitation(String toEmail, String candidateName, String jobTitle, String scheduledTime,
            String meetingLink) {
        String subject = "Interview Scheduled - " + jobTitle + " at HireSmart AI";
        String content = "Hello " + candidateName
                + ",\n\nCongratulations! You have been selected for an interview for the position: " +
                jobTitle + ".\n\nDate & Time: " + scheduledTime +
                "\nMeeting Room Link: " + meetingLink +
                "\n\nPlease ensure your camera and microphone are ready 5 minutes prior to the scheduled time.\n\nBest regards,\nHireSmart AI Recruitment Team";

        String htmlContent = "<div style=\"font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; max-width: 540px; margin: 0 auto; padding: 32px 24px; border: 1px solid #e2e8f0; border-radius: 16px; background-color: #ffffff;\">"
                + "<div style=\"text-align: center; margin-bottom: 24px;\">"
                + "<h2 style=\"color: #2563eb; margin: 0; font-size: 24px; font-weight: 800; letter-spacing: -0.5px;\">🎯 HireSmart AI</h2>"
                + "<p style=\"color: #64748b; font-size: 13px; margin: 4px 0 0;\">Smart Recruitment & Talent Management Platform</p>"
                + "</div>"
                + "<div style=\"background-color: #eff6ff; border: 1px solid #bfdbfe; border-radius: 12px; padding: 20px; text-align: center; margin-bottom: 20px;\">"
                + "<span style=\"background-color: #2563eb; color: #ffffff; font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; padding: 4px 12px; border-radius: 9999px;\">Interview Invitation</span>"
                + "<h3 style=\"color: #0f172a; margin: 12px 0 6px; font-size: 18px; font-weight: 700;\">" + jobTitle
                + "</h3>"
                + "<p style=\"color: #475569; font-size: 13px; margin: 0;\">Candidate: <strong>" + candidateName
                + "</strong></p>"
                + "</div>"
                + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 18px; margin-bottom: 24px;\">"
                + "<table style=\"width: 100%; border-collapse: collapse; font-size: 13px;\">"
                + "<tr><td style=\"color: #64748b; padding: 6px 0; font-weight: 600;\">📅 Scheduled Date & Time:</td><td style=\"color: #0f172a; font-weight: 700; text-align: right;\">"
                + scheduledTime.replace("T", " ") + "</td></tr>"
                + "<tr><td style=\"color: #64748b; padding: 6px 0; font-weight: 600;\">🏢 Platform:</td><td style=\"color: #0f172a; font-weight: 700; text-align: right;\">HireSmart AI Talent Network</td></tr>"
                + "</table>"
                + "</div>"
                + "<div style=\"text-align: center; margin-bottom: 24px;\">"
                + "<a href=\"" + meetingLink
                + "\" style=\"display: inline-block; background-color: #2563eb; color: #ffffff; font-weight: 700; font-size: 14px; padding: 12px 28px; border-radius: 10px; text-decoration: none; box-shadow: 0 2px 4px rgba(37,99,235,0.2);\">"
                + "🔗 Join Interview Room"
                + "</a>"
                + "<p style=\"color: #94a3b8; font-size: 11px; margin-top: 8px;\">Meeting link: " + meetingLink + "</p>"
                + "</div>"
                + "<p style=\"color: #64748b; font-size: 12px; line-height: 1.6; margin: 0 0 16px;\">Please ensure your camera and microphone are tested and join 5 minutes before the scheduled time.</p>"
                + "<hr style=\"border: none; border-top: 1px solid #f1f5f9; margin: 20px 0;\" />"
                + "<p style=\"color: #94a3b8; font-size: 11px; text-align: center; margin: 0;\">© 2026 HireSmart AI. All rights reserved.</p>"
                + "</div>";

        System.out.println("==================================================");
        System.out.println("[INTERVIEW INVITATION DISPATCH] Sending to: " + toEmail + " for: " + candidateName);
        System.out.println("Job: " + jobTitle + " | Time: " + scheduledTime + " | Link: " + meetingLink);
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, content, htmlContent);
    }

    private void sendEmailDirect(String toEmail, String subject, String body, String htmlContent) {
        // 1. Try Brevo HTTPS API First (Sends from hiresmartai22@gmail.com without
        // needing a domain, never blocked)
        if (sendViaBrevo(toEmail, subject, htmlContent)) {
            return;
        }

        // 2. Try Direct Gmail SMTP (Sends from hiresmartai22@gmail.com)
        try {
            if (mailSender != null && fromEmail != null && !fromEmail.trim().isEmpty()) {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "utf-8");
                String senderDisplayName = (fromName != null && !fromName.trim().isEmpty()) ? fromName.trim()
                        : "HireSmart AI";
                jakarta.mail.internet.InternetAddress fromAddr = new jakarta.mail.internet.InternetAddress(fromEmail,
                        senderDisplayName, "UTF-8");
                helper.setFrom(fromAddr);
                helper.setReplyTo(fromAddr);
                mimeMessage.setHeader("From", senderDisplayName + " <" + fromEmail + ">");
                mimeMessage.setHeader("Sender", senderDisplayName + " <" + fromEmail + ">");
                mimeMessage.setHeader("X-Mailer", "HireSmart AI Platform");
                helper.setTo(toEmail);
                helper.setSubject(subject);
                helper.setText(body, htmlContent);
                mailSender.send(mimeMessage);
                System.out
                        .println("🚀 [Email Sent] Successfully dispatched email from " + fromEmail + " to: " + toEmail);
                return;
            }
        } catch (Exception e) {
            System.err.println("⚠️ [Gmail SMTP Error] " + e.getMessage());
        }

        // 3. Fallback to Direct Port 465 SSL SMTP
        if (sendViaDirectSmtpSsl(toEmail, subject, htmlContent)) {
            return;
        }

        // 4. Fallback to Console
        System.out.println("--------------------------------------------------");
        System.out.println("TO: " + toEmail);
        System.out.println("SUBJECT: " + subject);
        System.out.println("BODY:\n" + body);
        System.out.println("--------------------------------------------------");
    }

    @Async
    public void sendApplicationStatusUpdate(String toEmail, String candidateName, String jobTitle, String newStatus) {
        String subject = "Application Status Update - " + jobTitle;
        String content = "Hello " + candidateName + ",\n\nYour application status for '" + jobTitle +
                "' has been updated to: " + newStatus +
                ".\n\nLog in to your candidate dashboard to view detailed feedback and next steps.\n\nBest regards,\nHireSmart AI";
        sendEmail(toEmail, subject, content);
    }

    @Async
    public void sendJobVacancyAlert(String toEmail, String candidateName, Job job, int matchScore, List<String> matchedSkills) {
        String greetingName = (candidateName != null && !candidateName.isBlank()) ? candidateName.trim() : "Valued Candidate";
        String companyName = (job.getCompany() != null && job.getCompany().getName() != null) ? job.getCompany().getName() : "HireSmart Enterprise Partner";
        String jobTitle = job.getTitle();
        String location = (job.getLocation() != null && !job.getLocation().isBlank()) ? job.getLocation() : "Hyderabad, Telangana / Hybrid";
        String empType = (job.getEmploymentType() != null && !job.getEmploymentType().isBlank()) ? job.getEmploymentType() : "Full-Time";
        String expLevel = (job.getExperienceLevel() != null && !job.getExperienceLevel().isBlank()) ? job.getExperienceLevel() : "Mid-Senior Level";
        String salaryStr = (job.getMinSalary() != null && job.getMaxSalary() != null)
                ? String.format("₹%,.0f — ₹%,.0f %s", job.getMinSalary(), job.getMaxSalary(), job.getCurrency() != null ? job.getCurrency() : "INR")
                : "Top Industry Compensation";

        String subject = "🎯 New Verified Job Alert: " + jobTitle + " at " + companyName + " (" + matchScore + "% Profile Fit)";

        StringBuilder skillsBadges = new StringBuilder();
        if (matchedSkills != null && !matchedSkills.isEmpty()) {
            for (String sk : matchedSkills) {
                skillsBadges.append("<span style=\"display: inline-block; background-color: #eff6ff; color: #1d4ed8; border: 1px solid #bfdbfe; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ")
                        .append(sk).append("</span> ");
            }
        } else {
            skillsBadges.append("<span style=\"display: inline-block; background-color: #eff6ff; color: #1d4ed8; border: 1px solid #bfdbfe; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Core Technical Capabilities</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "A new verified job vacancy matching your profile has just been published on HireSmart AI!\n\n"
                + "Role: " + jobTitle + "\n"
                + "Company: " + companyName + "\n"
                + "Location: " + location + " (" + empType + ")\n"
                + "Experience: " + expLevel + "\n"
                + "Compensation: " + salaryStr + "\n"
                + "AI Fit Score: " + matchScore + "%\n\n"
                + "Log in to view details and 1-Click Apply: https://frontend-seven-gamma-txc7puwr8y.vercel.app\n\n"
                + "Best regards,\nHireSmart AI Career Engine";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #2563eb, #4f46e5, #7c3aed);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Verified Vacancy Notification & AI Matching</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #eff6ff; border: 1px solid #bfdbfe; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #1d4ed8; text-transform: uppercase; letter-spacing: 0.8px;\">🚀 New Verified Opening</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 18px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "A new verified vacancy was just approved on HireSmart AI that aligns with your profile and technical background:"
                + "</p>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<div style=\"margin-bottom: 12px;\">"
                + "<span style=\"font-size: 12px; font-weight: 700; color: #2563eb; text-transform: uppercase;\">" + companyName + "</span>"
                + "<h3 style=\"margin: 4px 0 0; font-size: 20px; font-weight: 800; color: #0f172a;\">" + jobTitle + "</h3>"
                + "</div>"
                + "<div style=\"background-color: #ecfdf5; border: 1px solid #a7f3d0; border-radius: 10px; padding: 8px 12px; margin: 12px 0; font-size: 12px; font-weight: 700; color: #047857;\">"
                + "✨ <strong>" + matchScore + "% Profile Fit</strong> — Identified by HireSmart AI"
                + "</div>"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 12px; color: #334155; margin-top: 12px;\">"
                + "<tr><td style=\"padding: 4px 0;\">📍 <strong>Location:</strong> " + location + " (" + empType + ")</td></tr>"
                + "<tr><td style=\"padding: 4px 0;\">⭐ <strong>Experience:</strong> " + expLevel + "</td></tr>"
                + "<tr><td style=\"padding: 4px 0;\">💰 <strong>Compensation:</strong> " + salaryStr + "</td></tr>"
                + "</table>"
                + "<div style=\"margin-top: 14px; padding-top: 12px; border-top: 1px solid #e2e8f0;\">"
                + "<div style=\"font-size: 11px; font-weight: 700; color: #64748b; margin-bottom: 6px; text-transform: uppercase;\">Target Competencies:</div>"
                + skillsBadges.toString()
                + "</div>"
                + "</div>"
                + "<div style=\"text-align: center; margin: 24px 0 16px;\">"
                + "<a href=\"https://frontend-seven-gamma-txc7puwr8y.vercel.app\" style=\"display: inline-block; background: linear-gradient(135deg, #2563eb, #1d4ed8); color: #ffffff; font-weight: 700; font-size: 14px; padding: 14px 32px; border-radius: 12px; text-decoration: none; box-shadow: 0 4px 14px rgba(37, 99, 235, 0.35);\">"
                + "View Opening & 1-Click Apply on Portal &rarr;"
                + "</a>"
                + "</div>"
                + "<p style=\"margin: 0; font-size: 11px; color: #94a3b8; text-align: center; line-height: 1.5;\">"
                + "You received this alert because you are a registered job seeker on the HireSmart AI network."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong></p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Platform. All rights reserved.</p>"
                + "</td></tr></table></div>";

        System.out.println("==================================================");
        System.out.println("[JOB ALERT BROADCAST] Sent to: " + toEmail + " for: " + jobTitle + " at " + companyName);
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendProfileUpdatedAlert(String toEmail, String fullName, List<String> updatedFields, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Personal Computer / Smartphone";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔔 HireSmart AI — Security Notification: Profile Details Updated";

        StringBuilder fieldsList = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                fieldsList.append("• ").append(f).append("\n");
            }
        } else {
            fieldsList.append("• Personal information & educational credentials\n");
        }

        StringBuilder htmlBadges = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ").append(f).append("</span> ");
            }
        } else {
            htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Profile Information</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "This is a security notification to confirm that your HireSmart AI profile details were successfully updated.\n\n"
                + "Updated Sections:\n" + fieldsList.toString() + "\n"
                + "Session Details:\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Web Client: " + cleanBrowser + "\n"
                + "• Client IP: " + cleanIp + "\n"
                + "• Timestamp: " + timestamp + "\n\n"
                + "If you made these changes, no further action is needed.\n\n"
                + "Best regards,\nHireSmart AI Platform Security";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #2563eb);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Account Notifications</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #166534; text-transform: uppercase; letter-spacing: 0.8px;\">✓ Profile Updated</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "Your <strong>HireSmart AI</strong> profile was updated successfully. The following sections were modified:"
                + "</p>"
                + "<div style=\"margin-bottom: 20px;\">" + htmlBadges.toString() + "</div>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; color: #64748b; line-height: 1.5;\">"
                + "If you made these changes, you can safely disregard this email. If you did not update your profile, please review your account immediately."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendLoginSecurityAlert(String toEmail, String fullName, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Standard Client Device";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔐 HireSmart AI — Security Alert: New Login from " + cleanDevice;

        String textBody = "Hi " + greetingName + ",\n\n"
                + "A new login was just detected on your HireSmart AI account from:\n\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Browser: " + cleanBrowser + "\n"
                + "• Session IP: " + cleanIp + "\n"
                + "• Time: " + timestamp + "\n\n"
                + "If this was you, you can safely ignore this message. If you did not log in from this device, please reset your password immediately.\n\n"
                + "Best regards,\nHireSmart AI Security Team";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #f59e0b, #d97706, #b45309);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Authentication Guard</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #fffbeb; border: 1px solid #fde68a; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #b45309; text-transform: uppercase; letter-spacing: 0.8px;\">⚠️ Security Alert: New Login</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 18px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "We detected a new successful sign-in to your <strong>HireSmart AI</strong> account. Here are the exact hardware and session details:"
                + "</p>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 18px; font-size: 13px; color: #475569; line-height: 1.6;\">"
                + "<strong>Is this you?</strong> If you recently logged in from this device (<strong>" + cleanDevice + "</strong>), no action is required."
                + "</p>"
                + "<div style=\"background-color: #fef2f2; border-left: 4px solid #ef4444; border-radius: 8px; padding: 12px 16px; margin-bottom: 20px;\">"
                + "<p style=\"margin: 0; font-size: 12px; color: #991b1b; line-height: 1.5;\">"
                + "<strong>Did not log in from this device?</strong> If this wasn't you, your credentials may be compromised. Reset your password immediately to protect your applications."
                + "</p>"
                + "</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        System.out.println("==================================================");
        System.out.println("[LOGIN SECURITY ALERT] Sent to: " + toEmail + " from device: " + cleanDevice);
        System.out.println("==================================================");

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    @Async
    public void sendProfileUpdatedAlert(String toEmail, String fullName, List<String> updatedFields, String deviceModel, String os, String browser, String ipAddress) {
        String greetingName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Valued Member";
        String cleanDevice = (deviceModel != null && !deviceModel.isBlank()) ? deviceModel.trim() : "Personal Computer / Smartphone";
        String cleanOs = (os != null && !os.isBlank()) ? os.trim() : "Standard OS";
        String cleanBrowser = (browser != null && !browser.isBlank()) ? browser.trim() : "Web Browser";
        String cleanIp = (ipAddress != null && !ipAddress.isBlank() && !ipAddress.equals("0:0:0:0:0:0:0:1")) ? ipAddress.trim() : "127.0.0.1 (Local Client)";
        String timestamp = java.time.format.DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a 'IST'")
                .format(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kolkata")));

        String subject = "🔔 HireSmart AI — Security Notification: Profile Details Updated";

        StringBuilder fieldsList = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                fieldsList.append("• ").append(f).append("\n");
            }
        } else {
            fieldsList.append("• Personal information & educational credentials\n");
        }

        StringBuilder htmlBadges = new StringBuilder();
        if (updatedFields != null && !updatedFields.isEmpty()) {
            for (String f : updatedFields) {
                htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ ").append(f).append("</span> ");
            }
        } else {
            htmlBadges.append("<span style=\"display: inline-block; background-color: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 8px; margin: 3px;\">✓ Profile Information</span>");
        }

        String textBody = "Hi " + greetingName + ",\n\n"
                + "This is a security notification to confirm that your HireSmart AI profile details were successfully updated.\n\n"
                + "Updated Sections:\n" + fieldsList.toString() + "\n"
                + "Session Details:\n"
                + "• Device Model: " + cleanDevice + "\n"
                + "• Operating System: " + cleanOs + "\n"
                + "• Web Client: " + cleanBrowser + "\n"
                + "• Client IP: " + cleanIp + "\n"
                + "• Timestamp: " + timestamp + "\n\n"
                + "If you made these changes, no further action is needed.\n\n"
                + "Best regards,\nHireSmart AI Platform Security";

        String htmlContent = "<div style=\"background-color: #f1f5f9; padding: 36px 16px; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;\">"
                + "<table align=\"center\" border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"max-width: 580px; background-color: #ffffff; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05); border: 1px solid #e2e8f0;\">"
                + "<tr><td height=\"6\" style=\"background: linear-gradient(90deg, #10b981, #06b6d4, #2563eb);\"></td></tr>"
                + "<tr><td style=\"padding: 32px 32px 12px; text-align: center;\">"
                + "<h1 style=\"margin: 0; font-size: 24px; font-weight: 800; color: #0f172a;\">🎯 Hire<span style=\"color: #2563eb;\">Smart</span> AI</h1>"
                + "<p style=\"margin: 4px 0 0; font-size: 13px; color: #64748b; font-weight: 500;\">Security & Account Notifications</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 12px 36px 32px;\">"
                + "<div style=\"background-color: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 9999px; padding: 5px 12px; margin-bottom: 16px; display: inline-block;\">"
                + "<span style=\"font-size: 11px; font-weight: 700; color: #166534; text-transform: uppercase; letter-spacing: 0.8px;\">✓ Profile Updated</span>"
                + "</div>"
                + "<h2 style=\"margin: 0 0 8px; font-size: 19px; font-weight: 800; color: #0f172a;\">Hi " + greetingName + ",</h2>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; line-height: 1.6; color: #475569;\">"
                + "Your <strong>HireSmart AI</strong> profile was updated successfully. The following sections were modified:"
                + "</p>"
                + "<div style=\"margin-bottom: 20px;\">" + htmlBadges.toString() + "</div>"
                + "<div style=\"background: linear-gradient(135deg, #f8fafc, #f1f5f9); border: 1px solid #cbd5e1; border-radius: 16px; padding: 22px; margin-bottom: 20px;\">"
                + "<table border=\"0\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"font-size: 13px; color: #334155;\">"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">📱 Device Model:</td><td style=\"padding: 6px 0; font-weight: 800; color: #1d4ed8;\">" + cleanDevice + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🖥️ Operating System:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanOs + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🌐 Web Client:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + cleanBrowser + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🛡️ Client IP:</td><td style=\"padding: 6px 0; font-family: monospace; font-weight: 700; color: #0f172a;\">" + cleanIp + "</td></tr>"
                + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">🕒 Date & Time:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + timestamp + "</td></tr>"
                + "</table>"
                + "</div>"
                + "<p style=\"margin: 0 0 16px; font-size: 13px; color: #64748b; line-height: 1.5;\">"
                + "If you made these changes, you can safely disregard this email. If you did not update your profile, please review your account immediately."
                + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"padding: 20px 36px; background-color: #f8fafc; border-top: 1px solid #e2e8f0; text-align: center;\">"
                + "<p style=\"margin: 0 0 4px; font-size: 12px; color: #64748b;\">Sent directly from <strong>hiresmartai22@gmail.com</strong> • HireSmart AI Security Cloud</p>"
                + "<p style=\"margin: 0; font-size: 11px; color: #cbd5e1;\">© 2026 HireSmart AI Inc. All rights reserved.</p>"
                + "</td></tr></table></div>";

        sendEmailDirect(toEmail, subject, textBody, htmlContent);
    }

    private void sendEmail(String toEmail, String subject, String body) {
        String code = extractCode(body);
        String htmlContent = "<div style=\"font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; max-width: 520px; margin: 0 auto; padding: 28px; border: 1px solid #e2e8f0; border-radius: 16px; background-color: #ffffff;\">"
                + "<div style=\"text-align: center; margin-bottom: 24px;\">"
                + "<h2 style=\"color: #2563eb; margin: 0; font-size: 24px; font-weight: 800; letter-spacing: -0.5px;\">🎯 HireSmart AI</h2>"
                + "<p style=\"color: #64748b; font-size: 13px; margin: 4px 0 0;\">Smart Recruitment & Talent Management Platform</p>"
                + "</div>"
                + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 24px; text-align: center; margin-bottom: 20px;\">"
                + "<p style=\"color: #475569; font-size: 14px; margin: 0 0 14px; font-weight: 500;\">Your 6-Digit Verification Code:</p>"
                + "<div style=\"font-size: 32px; font-weight: 800; letter-spacing: 8px; color: #2563eb; font-family: monospace; background: #ffffff; display: inline-block; padding: 10px 24px; border-radius: 10px; border: 2px dashed #93c5fd;\">"
                + code
                + "</div>"
                + "<p style=\"color: #94a3b8; font-size: 12px; margin: 14px 0 0;\">Code valid for 15 minutes.</p>"
                + "</div>"
                + "<p style=\"color: #64748b; font-size: 13px; line-height: 1.6; margin: 0;\">Enter this code on the verification screen to activate your account and access your dashboard.</p>"
                + "<hr style=\"border: none; border-top: 1px solid #f1f5f9; margin: 20px 0;\" />"
                + "<p style=\"color: #94a3b8; font-size: 11px; text-align: center; margin: 0;\">© 2026 HireSmart AI. All rights reserved.</p>"
                + "</div>";

        // 1. Try Brevo HTTPS API First (Sends from hiresmartai22@gmail.com without
        // needing a domain, never blocked)
        if (sendViaBrevo(toEmail, subject, htmlContent)) {
            return;
        }

        // 2. Try Direct Gmail SMTP First (Sends from hiresmartai22@gmail.com to any
        // recipient worldwide)
        try {
            if (mailSender != null && fromEmail != null && !fromEmail.trim().isEmpty()) {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "utf-8");
                String senderDisplayName = (fromName != null && !fromName.trim().isEmpty()) ? fromName.trim()
                        : "HireSmart AI";
                jakarta.mail.internet.InternetAddress fromAddr = new jakarta.mail.internet.InternetAddress(fromEmail,
                        senderDisplayName, "UTF-8");
                helper.setFrom(fromAddr);
                helper.setReplyTo(fromAddr);
                mimeMessage.setHeader("From", senderDisplayName + " <" + fromEmail + ">");
                mimeMessage.setHeader("Sender", senderDisplayName + " <" + fromEmail + ">");
                mimeMessage.setHeader("X-Mailer", "HireSmart AI Platform");
                helper.setTo(toEmail);
                helper.setSubject(subject);
                helper.setText(body, htmlContent);
                mailSender.send(mimeMessage);
                System.out
                        .println("🚀 [Email Sent] Successfully dispatched email from " + fromEmail + " to: " + toEmail);
                return;
            }
        } catch (Exception e) {
            System.err.println("⚠️ [Gmail SMTP Error] " + e.getMessage());
        }

        // 3. Fallback to Direct Port 465 SSL SMTP
        if (sendViaDirectSmtpSsl(toEmail, subject, htmlContent)) {
            return;
        }

        // 4. Fallback to Console
        System.out.println("--------------------------------------------------");
        System.out.println("TO: " + toEmail);
        System.out.println("SUBJECT: " + subject);
        System.out.println("BODY:\n" + body);
        System.out.println("--------------------------------------------------");
    }

    private boolean sendViaDirectSmtpSsl(String toEmail, String subject, String htmlContent) {
        String user = (fromEmail != null && !fromEmail.isBlank()) ? fromEmail.trim() : "hiresmartai22@gmail.com";
        String pass = (mailPassword != null && !mailPassword.isBlank()) ? mailPassword.trim() : "wjcifjmhaolxdkhs";

        try {
            java.util.Properties props = new java.util.Properties();
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "465");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.socketFactory.port", "465");
            props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.put("mail.smtp.socketFactory.fallback", "false");
            props.put("mail.smtp.ssl.trust", "smtp.gmail.com");
            props.put("mail.smtp.connectiontimeout", "6000");
            props.put("mail.smtp.timeout", "6000");

            jakarta.mail.Session session = jakarta.mail.Session.getInstance(props, new jakarta.mail.Authenticator() {
                @Override
                protected jakarta.mail.PasswordAuthentication getPasswordAuthentication() {
                    return new jakarta.mail.PasswordAuthentication(user, pass);
                }
            });

            MimeMessage msg = new MimeMessage(session);
            msg.setFrom(new jakarta.mail.internet.InternetAddress(user, fromName != null ? fromName : "HireSmart AI",
                    "UTF-8"));
            msg.setRecipient(jakarta.mail.Message.RecipientType.TO, new jakarta.mail.internet.InternetAddress(toEmail));
            msg.setSubject(subject, "UTF-8");
            msg.setContent(htmlContent, "text/html; charset=UTF-8");

            jakarta.mail.Transport.send(msg);
            System.out.println("🚀 [Direct SSL SMTP Sent] Dispatched email to: " + toEmail);
            return true;
        } catch (Exception e) {
            System.err.println("⚠️ [Direct SSL SMTP Error] " + e.getMessage());
            return false;
        }
    }

    private boolean sendViaBrevo(String toEmail, String subject, String htmlContent) {
        String key = (brevoApiKey != null && !brevoApiKey.isBlank()) ? brevoApiKey.trim()
                : System.getenv("BREVO_API_KEY");
        if (key == null || key.isBlank()) {
            return false;
        }

        try {
            HttpClient client = HttpClient.newHttpClient();
            String senderEmail = (fromEmail != null && !fromEmail.isBlank()) ? fromEmail.trim()
                    : "hiresmartai22@gmail.com";
            String senderName = (fromName != null && !fromName.isBlank()) ? fromName.trim() : "HireSmart AI";

            Map<String, Object> payload = Map.of(
                    "sender", Map.of("name", senderName, "email", senderEmail),
                    "to", List.of(Map.of("email", toEmail)),
                    "subject", subject,
                    "htmlContent", htmlContent);

            String jsonPayload = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .header("api-key", key)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                System.out.println("🚀 [Brevo Email Sent] Dispatched to " + toEmail + " from " + senderEmail
                        + " via Brevo API! Response: " + response.body());
                return true;
            } else {
                System.err.println("⚠️ [Brevo Error] Code " + response.statusCode() + ": " + response.body());
            }
        } catch (Exception e) {
            System.err.println("⚠️ [Brevo Dispatch Error] " + e.getMessage());
        }
        return false;
    }

    private String extractCode(String body) {
        Matcher m = Pattern.compile("\\b\\d{6}\\b").matcher(body);
        if (m.find())
            return m.group();
        return "------";
    }
}
