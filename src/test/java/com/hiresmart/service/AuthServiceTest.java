package com.hiresmart.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.config.JwtTokenProvider;
import com.hiresmart.dto.AuthDtos;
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
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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
        authService = new AuthService(
                userRepository,
                candidateRepository,
                recruiterRepository,
                companyRepository,
                emailVerificationRepository,
                passwordEncoder,
                new JwtTokenProvider(),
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
}
