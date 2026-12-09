package com.hiresmart.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.config.JwtTokenProvider;
import com.hiresmart.dto.AuthDtos;
import com.hiresmart.entity.Company;
import com.hiresmart.entity.EmailVerification;
import com.hiresmart.entity.Recruiter;
import com.hiresmart.entity.User;
import com.hiresmart.repository.CandidateRepository;
import com.hiresmart.repository.CompanyRepository;
import com.hiresmart.repository.EmailVerificationRepository;
import com.hiresmart.repository.RecruiterRepository;
import com.hiresmart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private CandidateRepository candidateRepository;
    @Mock private RecruiterRepository recruiterRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private EmailVerificationRepository emailVerificationRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtTokenProvider tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret", "MDEyMzQ1Njc4OUFCQ0RFRjAxMjM0NTY3ODlBQkNERUY=");
        authService = new AuthService(
                userRepository,
                candidateRepository,
                recruiterRepository,
                companyRepository,
                emailVerificationRepository,
                passwordEncoder,
                tokenProvider,
                new EmailNotificationService(new ObjectMapper()));
    }

    @Test
    void registrationRejectsAdminRoleBeforePersistence() {
        AuthDtos.RegisterRequest request = new AuthDtos.RegisterRequest();
        request.setRole("ADMIN");

        assertThrows(IllegalArgumentException.class, () -> authService.register(request));

        verifyNoInteractions(userRepository, candidateRepository, recruiterRepository, companyRepository);
    }

    @Test
    void passwordLoginRejectsUnverifiedAccount() {
        AuthDtos.LoginRequest request = new AuthDtos.LoginRequest();
        request.setEmail("candidate@example.com");
        request.setPassword("ValidPass123");
        User user = new User();
        user.setEmail("candidate@example.com");
        user.setPasswordHash("encoded-password");
        user.setIsVerified(false);
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("ValidPass123", "encoded-password")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> authService.login(request));
    }

    @Test
    void onboardingCannotChangeAdminRole() {
        AuthDtos.RoleSelectionRequest request = new AuthDtos.RoleSelectionRequest();
        request.setRole("CANDIDATE");
        User admin = new User();
        admin.setRole("ADMIN");
        when(userRepository.findById(7L)).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class, () -> authService.updateRole(request, 7L));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(candidateRepository, recruiterRepository, companyRepository);
    }

    @Test
    void googleWelcomeEmailFailureDoesNotFailAuthentication() {
        EmailNotificationService unavailableEmailService = new EmailNotificationService(new ObjectMapper()) {
            @Override
            public void sendWelcomeEmail(String toEmail, String fullName, String role) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email unavailable");
            }
        };
        AuthService service = new AuthService(
                userRepository,
                candidateRepository,
                recruiterRepository,
                companyRepository,
                emailVerificationRepository,
                passwordEncoder,
                new JwtTokenProvider(),
                unavailableEmailService);
        User user = new User();
        user.setEmail("candidate@example.com");
        user.setFullName("Candidate");
        user.setRole("CANDIDATE");

        assertDoesNotThrow(() -> service.sendWelcomeEmailBestEffort(user));
    }

    @Test
    void resendOtpEnforcesCooldownRateLimit() {
        User user = new User();
        user.setEmail("candidate@example.com");
        user.setFullName("Candidate");
        user.setIsVerified(false);
        EmailVerification recent = new EmailVerification();
        recent.setCreatedAt(LocalDateTime.now().minusSeconds(10));
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(user));
        when(emailVerificationRepository.findTopByEmailAndPurposeOrderByCreatedAtDesc("candidate@example.com", "REGISTRATION"))
                .thenReturn(Optional.of(recent));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> authService.resendOtp("candidate@example.com", "REGISTRATION"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatusCode());
    }

    @Test
    void resetPasswordRejectsAfterMaxAttempts() {
        User user = new User();
        user.setEmail("candidate@example.com");
        EmailVerification verification = new EmailVerification();
        verification.setOtpCode("123456");
        verification.setAttemptsCount(5);
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(user));
        when(emailVerificationRepository
                .findTopByEmailAndPurposeAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        eq("candidate@example.com"), eq("PASSWORD_RESET"), any(LocalDateTime.class)))
                .thenReturn(Optional.of(verification));

        AuthDtos.ResetPasswordRequest request = new AuthDtos.ResetPasswordRequest();
        request.setEmail("candidate@example.com");
        request.setOtpCode("123456");
        request.setNewPassword("NewValidPass1");

        assertThrows(IllegalArgumentException.class, () -> authService.resetPassword(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void recruiterOnboardingPersistsRecruiterAndCompanyProfileFields() {
        User user = new User();
        user.setId(12L);
        user.setEmail("hr@acme.example");
        user.setFullName("Priya Sharma");
        user.setRole("CANDIDATE");

        Company savedCompany = new Company();
        savedCompany.setId(30L);
        savedCompany.setName("Acme Hiring");

        when(userRepository.findById(12L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(companyRepository.findByName("Acme Hiring")).thenReturn(Optional.empty());
        when(companyRepository.save(any(Company.class))).thenReturn(savedCompany);
        when(recruiterRepository.findByUser(user)).thenReturn(Optional.empty());
        when(recruiterRepository.save(any(Recruiter.class))).thenAnswer(inv -> {
            Recruiter r = inv.getArgument(0);
            r.setId(44L);
            return r;
        });

        AuthDtos.RoleSelectionRequest request = new AuthDtos.RoleSelectionRequest();
        request.setRole("RECRUITER");
        request.setCompanyName("Acme Hiring");
        request.setDesignation("Talent Lead");
        request.setPhone("+919876543219");
        request.setCompanyEmail("hr@acme.example");
        request.setCompanyWebsite("https://acme.example");
        request.setCompanyLocation("Bengaluru");
        request.setIndustry("FinTech");
        request.setCompanyDescription("FinTech hiring team.");

        AuthDtos.AuthResponse response = authService.updateRole(request, 12L);

        assertEquals("RECRUITER", response.getRole());
        assertEquals("Acme Hiring", response.getCompanyName());
        verify(recruiterRepository).save(argThat(r ->
                "Talent Lead".equals(r.getTitle())
                        && "+919876543219".equals(r.getPhone())
                        && "hr@acme.example".equals(r.getCompanyEmail())));
    }
}
