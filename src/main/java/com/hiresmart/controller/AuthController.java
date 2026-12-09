package com.hiresmart.controller;

import com.hiresmart.dto.AuthDtos;
import com.hiresmart.service.AuthService;
import com.hiresmart.service.EmailNotificationService;
import com.hiresmart.util.DeviceParserUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final EmailNotificationService emailNotificationService;

    public AuthController(AuthService authService, EmailNotificationService emailNotificationService) {
        this.authService = authService;
        this.emailNotificationService = emailNotificationService;
    }

    private void triggerLoginSecurityAlert(AuthDtos.AuthResponse authResponse, String clientDeviceModel, HttpServletRequest httpRequest) {
        if (authResponse == null || authResponse.getEmail() == null) return;
        try {
            String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : "";
            String ip = httpRequest != null ? httpRequest.getRemoteAddr() : "Unknown";
            DeviceParserUtil.DeviceInfo deviceInfo = DeviceParserUtil.parseUserAgent(userAgent, clientDeviceModel);
            emailNotificationService.sendLoginSecurityAlert(
                authResponse.getEmail(),
                authResponse.getFullName(),
                deviceInfo.getDeviceModel(),
                deviceInfo.getOs(),
                deviceInfo.getBrowser(),
                ip
            );
        } catch (Exception e) {
            System.err.println("⚠️ Could not dispatch login security alert: " + e.getMessage());
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        try {
            return ResponseEntity.ok(authService.register(request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody AuthDtos.LoginRequest request, HttpServletRequest httpRequest) {
        try {
            AuthDtos.AuthResponse response = authService.login(request);
            triggerLoginSecurityAlert(response, request.getDeviceModel(), httpRequest);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/send-login-otp")
    public ResponseEntity<?> sendLoginOtp(@Valid @RequestBody AuthDtos.SendLoginOtpRequest request) {
        try {
            authService.sendLoginOtp(request.getEmail());
            return ResponseEntity.ok(Map.of("message", "Login OTP has been dispatched to " + request.getEmail()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/verify-login-otp")
    public ResponseEntity<?> verifyLoginOtp(@Valid @RequestBody AuthDtos.VerifyLoginOtpRequest request, HttpServletRequest httpRequest) {
        try {
            AuthDtos.AuthResponse response = authService.verifyLoginOtp(request);
            triggerLoginSecurityAlert(response, request.getDeviceModel(), httpRequest);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@Valid @RequestBody AuthDtos.GoogleAuthRequest request, HttpServletRequest httpRequest) {
        try {
            AuthDtos.AuthResponse response = authService.loginWithGoogle(request);
            triggerLoginSecurityAlert(response, request.getDeviceModel(), httpRequest);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/choose-role")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> chooseRole(@Valid @RequestBody AuthDtos.RoleSelectionRequest request,
                                        Authentication authentication) {
        try {
            Claims claims = (Claims) authentication.getDetails();
            Long userId = claims.get("userId", Long.class);
            return ResponseEntity.ok(authService.updateRole(request, userId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@Valid @RequestBody AuthDtos.OtpVerifyRequest request) {
        boolean verified = authService.verifyOtp(request);
        if (verified) {
            return ResponseEntity.ok(Map.of("message", "Email verification successful!"));
        }
        return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired OTP code."));
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@Valid @RequestBody AuthDtos.ResendOtpRequest request) {
        try {
            authService.resendOtp(request.getEmail(), request.getPurpose());
            return ResponseEntity.ok(Map.of("message", "A new OTP has been dispatched to " + request.getEmail()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody AuthDtos.ForgotPasswordRequest request) {
        try {
            authService.forgotPassword(request.getEmail());
            return ResponseEntity.ok(Map.of("message", "Password reset code sent to " + request.getEmail()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody AuthDtos.ResetPasswordRequest request) {
        try {
            authService.resetPassword(request);
            return ResponseEntity.ok(Map.of("message", "Password has been reset successfully! You can now login."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/notify-login")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> notifyLogin(@RequestBody AuthDtos.NotifyLoginRequest request,
                                         Authentication authentication,
                                         HttpServletRequest httpRequest) {
        try {
            String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : "";
            String ip = httpRequest != null ? httpRequest.getRemoteAddr() : "";
            DeviceParserUtil.DeviceInfo deviceInfo = DeviceParserUtil.parseUserAgent(userAgent, request.getDeviceModel());
            emailNotificationService.sendLoginSecurityAlert(
                authentication.getName(),
                request.getFullName(),
                deviceInfo.getDeviceModel(),
                deviceInfo.getOs(),
                deviceInfo.getBrowser(),
                ip
            );
            return ResponseEntity.ok(Map.of("message", "Login notification dispatched"));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of("warning", "Notification failed: " + e.getMessage()));
        }
    }

    @PostMapping("/profile-updated")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> profileUpdated(@RequestBody AuthDtos.ProfileUpdatedNotificationRequest request,
                                             Authentication authentication,
                                             HttpServletRequest httpRequest) {
        try {
            String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : "";
            String ip = httpRequest != null ? httpRequest.getRemoteAddr() : "";
            DeviceParserUtil.DeviceInfo deviceInfo = DeviceParserUtil.parseUserAgent(userAgent, request.getDeviceModel());
            emailNotificationService.sendProfileUpdatedAlert(
                authentication.getName(),
                request.getFullName(),
                request.getUpdatedFields(),
                deviceInfo.getDeviceModel(),
                deviceInfo.getOs(),
                deviceInfo.getBrowser(),
                ip
            );
            return ResponseEntity.ok(Map.of("message", "Profile update notification dispatched"));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of("warning", "Notification failed: " + e.getMessage()));
        }
    }
}
