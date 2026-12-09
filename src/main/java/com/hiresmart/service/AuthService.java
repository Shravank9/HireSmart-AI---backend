package com.hiresmart.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.hiresmart.config.JwtTokenProvider;
import com.hiresmart.dto.AuthDtos;
import com.hiresmart.entity.*;
import com.hiresmart.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.util.List;

@Service
public class AuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final RecruiterRepository recruiterRepository;
    private final CompanyRepository companyRepository;
    private final EmailVerificationRepository emailVerificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService notificationService;
    private volatile GoogleIdTokenVerifier googleIdTokenVerifier;

    @Value("${google.client-id:}")
    private String googleClientId;

    public AuthService(UserRepository userRepository,
                       CandidateRepository candidateRepository,
                       RecruiterRepository recruiterRepository,
                       CompanyRepository companyRepository,
                       EmailVerificationRepository emailVerificationRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       EmailNotificationService emailNotificationService) {
        this(userRepository, candidateRepository, recruiterRepository, companyRepository,
                emailVerificationRepository, passwordEncoder, tokenProvider, emailNotificationService, null);
    }

    @Autowired
    public AuthService(UserRepository userRepository,
                       CandidateRepository candidateRepository,
                       RecruiterRepository recruiterRepository,
                       CompanyRepository companyRepository,
                       EmailVerificationRepository emailVerificationRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       EmailNotificationService emailNotificationService,
                       InAppNotificationService notificationService) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyRepository = companyRepository;
        this.emailVerificationRepository = emailVerificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.emailNotificationService = emailNotificationService;
        this.notificationService = notificationService;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String role = request.getRole() != null ? request.getRole().trim().toUpperCase() : "";
        if (!"CANDIDATE".equals(role) && !"RECRUITER".equals(role)) {
            throw new IllegalArgumentException("Role must be CANDIDATE or RECRUITER.");
        }
        if (request.getEmail() == null || request.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email address is required.");
        }
        if (request.getPassword() == null || request.getPassword().length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters long.");
        }
        if (!request.getPassword().matches(".*[a-zA-Z].*") || !request.getPassword().matches(".*\\d.*")) {
            throw new IllegalArgumentException("Password must contain at least one letter and one number.");
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            validatePhoneNumber(request.getPhone());
        }
        if (userRepository.existsByEmail(request.getEmail().toLowerCase().trim())) {
            throw new IllegalArgumentException("An account with email " + request.getEmail() + " already exists.");
        }

        User user = new User();
        user.setEmail(request.getEmail().toLowerCase().trim());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());
        user.setRole(role);
        user.setIsVerified(false);
        user.setStatus("ACTIVE");
        user = userRepository.save(user);

        Long candidateId = null;
        Long recruiterId = null;
        Long companyId = null;
        String companyName = null;

        if ("CANDIDATE".equals(role)) {
            Candidate candidate = new Candidate();
            candidate.setUser(user);
            candidate.setTitle("Software Candidate");
            if (request.getPhone() != null) candidate.setPhone(request.getPhone());
            if (request.getDegree() != null || request.getCollege() != null) {
                String eduJson = String.format("[{\"degree\":\"%s\",\"institution\":\"%s\",\"graduationYear\":\"%s\",\"cgpa\":\"%s\"}]",
                        request.getDegree() != null ? request.getDegree().replace("\"", "\\\"") : "",
                        request.getCollege() != null ? request.getCollege().replace("\"", "\\\"") : "",
                        request.getGraduationYear() != null ? request.getGraduationYear().toString() : "",
                        request.getCgpa() != null ? request.getCgpa().replace("\"", "\\\"") : "");
                candidate.setEducationJson(eduJson);
            }
            candidate = candidateRepository.save(candidate);
            candidateId = candidate.getId();
        } else if ("RECRUITER".equals(role)) {
            String compName = request.getCompanyName() != null ? request.getCompanyName() : "Tech Solutions Inc";
            Company company = companyRepository.findByName(compName)
                    .orElseGet(() -> {
                        Company newComp = new Company();
                        newComp.setName(compName);
                        newComp.setIndustry(request.getIndustry() != null ? request.getIndustry() : "Technology & Software");
                        if (request.getCompanyWebsite() != null) newComp.setWebsite(request.getCompanyWebsite());
                        return companyRepository.save(newComp);
                    });
            companyId = company.getId();
            companyName = company.getName();

            Recruiter recruiter = new Recruiter();
            recruiter.setUser(user);
            recruiter.setCompany(company);
            if (request.getPhone() != null) recruiter.setPhone(request.getPhone());
            recruiter = recruiterRepository.save(recruiter);
            recruiterId = recruiter.getId();
        }

        // Generate & send OTP
        String otp = generateAndSaveOtp(user.getEmail(), "REGISTRATION");
        emailNotificationService.sendRegistrationOtp(user.getEmail(), user.getFullName(), otp);

        AuthDtos.AuthResponse response = new AuthDtos.AuthResponse(null, user.getId(), user.getEmail(), user.getFullName(), user.getRole());
        response.setCandidateId(candidateId);
        response.setRecruiterId(recruiterId);
        response.setCompanyId(companyId);
        response.setCompanyName(companyName);
        return response;
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }

        if (!Boolean.TRUE.equals(user.getIsVerified())) {
            throw new IllegalArgumentException("Account is not verified. Complete email verification first.");
        }
        if ("SUSPENDED".equals(user.getStatus())) {
            throw new IllegalArgumentException("Your account has been suspended. Contact admin.");
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public void sendLoginOtp(String email) {
        String cleanEmail = email.toLowerCase().trim();
        User user = userRepository.findByEmail(cleanEmail)
                .orElseThrow(() -> new IllegalArgumentException("No account found with email: " + email + ". Please register first."));

        if (!Boolean.TRUE.equals(user.getIsVerified())) {
            throw new IllegalArgumentException("Verify your email address before requesting a login code.");
        }
        if ("SUSPENDED".equals(user.getStatus())) {
            throw new IllegalArgumentException("Your account has been suspended. Contact admin.");
        }

        String otp = generateAndSaveOtp(cleanEmail, "LOGIN");
        emailNotificationService.sendLoginOtp(cleanEmail, user.getFullName(), otp);
    }

    @Transactional
    public AuthDtos.AuthResponse verifyLoginOtp(AuthDtos.VerifyLoginOtpRequest request) {
        String cleanEmail = request.getEmail().toLowerCase().trim();
        String inputCode = request.getOtpCode() != null ? request.getOtpCode().trim() : "";

        User user = userRepository.findByEmail(cleanEmail)
                .orElseThrow(() -> new IllegalArgumentException("No account found with this email."));

        if (!Boolean.TRUE.equals(user.getIsVerified())) {
            throw new IllegalArgumentException("Verify your email address before requesting a login code.");
        }
        if ("SUSPENDED".equals(user.getStatus())) {
            throw new IllegalArgumentException("Your account has been suspended. Contact admin.");
        }

        boolean valid = emailVerificationRepository
                .findTopByEmailAndPurposeAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        cleanEmail, "LOGIN", LocalDateTime.now())
                .map(v -> {
                    v.setAttemptsCount(v.getAttemptsCount() + 1);
                    if (v.getAttemptsCount() > 5) {
                        emailVerificationRepository.save(v);
                        return false;
                    }
                    if (v.getOtpCode().equals(inputCode)) {
                        v.setIsUsed(true);
                        emailVerificationRepository.save(v);
                        return true;
                    }
                    emailVerificationRepository.save(v);
                    return false;
                }).orElse(false);

        if (!valid) {
            throw new IllegalArgumentException("Invalid or expired login code. Please request a new code.");
        }

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthDtos.AuthResponse loginWithGoogle(AuthDtos.GoogleAuthRequest request) {
        try {
            if (googleClientId == null || googleClientId.isBlank()) {
                throw new IllegalArgumentException("Google Sign-In is not configured.");
            }
            GoogleIdToken idToken = getGoogleIdTokenVerifier().verify(request.getCredential());
            if (idToken == null || !Boolean.TRUE.equals(idToken.getPayload().getEmailVerified())) {
                throw new IllegalArgumentException("Invalid or unverified Google identity token.");
            }

            GoogleIdToken.Payload payload = idToken.getPayload();
            String googleEmail = payload.getEmail().toLowerCase().trim();
            String googleSubject = payload.getSubject();
            if (googleEmail.isBlank() || googleSubject == null || googleSubject.isBlank()) {
                throw new IllegalArgumentException("Google identity token is missing required identity claims.");
            }
            String name = (String) payload.get("name");
            String picture = (String) payload.get("picture");
            if (name == null || name.isBlank()) name = "Google User";

            // Existing user login
            User existing = userRepository.findByGoogleSubject(googleSubject)
                    .orElseGet(() -> userRepository.findByEmail(googleEmail).orElse(null));
            if (existing != null) {
                if ("SUSPENDED".equals(existing.getStatus())) {
                    throw new IllegalArgumentException("Your account has been suspended. Contact admin.");
                }
                if (existing.getGoogleSubject() != null && !existing.getGoogleSubject().equals(googleSubject)) {
                    throw new IllegalArgumentException("This email is already linked to a different Google account.");
                }
                existing.setGoogleSubject(googleSubject);
                existing.setIsVerified(true);
                if ((existing.getAvatarUrl() == null || existing.getAvatarUrl().isBlank()) && picture != null) {
                    existing.setAvatarUrl(picture);
                }
                userRepository.save(existing);
                return buildAuthResponse(existing);
            }

            // New user registration via Google
            String requestedRole = request.getRole() != null ? request.getRole().trim().toUpperCase() : "";
            String targetRole = "RECRUITER".equals(requestedRole) ? "RECRUITER" : "CANDIDATE";

            User newUser = new User();
            newUser.setEmail(googleEmail);
            newUser.setFullName(name);
            newUser.setPasswordHash(passwordEncoder.encode(java.util.UUID.randomUUID().toString()));
            newUser.setRole(targetRole);
            newUser.setGoogleSubject(googleSubject);
            newUser.setIsVerified(true);
            newUser.setStatus("ACTIVE");
            if (picture != null) newUser.setAvatarUrl(picture);
            newUser = userRepository.save(newUser);

            if ("CANDIDATE".equals(targetRole)) {
                Candidate c = new Candidate();
                c.setUser(newUser);
                c.setTitle("Software Candidate");
                candidateRepository.save(c);
            } else if ("RECRUITER".equals(targetRole)) {
                Company company = companyRepository.findByName("Tech Solutions Inc")
                        .orElseGet(() -> {
                            Company nc = new Company();
                            nc.setName("Tech Solutions Inc");
                            nc.setIndustry("Technology & Software");
                            return companyRepository.save(nc);
                        });
                Recruiter r = new Recruiter();
                r.setUser(newUser);
                r.setCompany(company);
                recruiterRepository.save(r);
            }

            sendWelcomeEmailBestEffort(newUser);
            if (notificationService != null) {
                notificationService.createForRole("ADMIN", "USER_REGISTERED",
                        "New Google user registered",
                        newUser.getFullName() + " (" + newUser.getEmail() + ") joined via Google.",
                        "/admin-users");
            }

            return buildAuthResponse(newUser);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Google Sign-In failed. Verify the configured OAuth client and try again.");
        }
    }

    void sendWelcomeEmailBestEffort(User user) {
        try {
            emailNotificationService.sendWelcomeEmail(user.getEmail(), user.getFullName(), user.getRole());
        } catch (ResponseStatusException e) {
            logger.warn("Google account was created, but the welcome email could not be sent (HTTP {}).",
                    e.getStatusCode().value());
        }
    }

    private GoogleIdTokenVerifier getGoogleIdTokenVerifier() throws Exception {
        GoogleIdTokenVerifier verifier = googleIdTokenVerifier;
        if (verifier == null) {
            synchronized (this) {
                verifier = googleIdTokenVerifier;
                if (verifier == null) {
                    verifier = new GoogleIdTokenVerifier.Builder(
                            GoogleNetHttpTransport.newTrustedTransport(),
                            JacksonFactory.getDefaultInstance())
                            .setAudience(List.of(googleClientId.trim()))
                            .build();
                    googleIdTokenVerifier = verifier;
                }
            }
        }
        return verifier;
    }

    private AuthDtos.AuthResponse buildAuthResponse(User user) {
        String token = tokenProvider.generateToken(user.getEmail(), user.getId(), user.getRole(), user.getFullName());
        AuthDtos.AuthResponse response = new AuthDtos.AuthResponse(token, user.getId(), user.getEmail(), user.getFullName(), user.getRole());
        response.setAvatarUrl(user.getAvatarUrl());

        if ("CANDIDATE".equals(user.getRole())) {
            candidateRepository.findByUserId(user.getId()).ifPresent(c -> response.setCandidateId(c.getId()));
        } else if ("RECRUITER".equals(user.getRole())) {
            recruiterRepository.findByUserId(user.getId()).ifPresent(r -> {
                response.setRecruiterId(r.getId());
                if (r.getCompany() != null) {
                    response.setCompanyId(r.getCompany().getId());
                    response.setCompanyName(r.getCompany().getName());
                }
            });
        }
        return response;
    }

    public boolean verifyOtp(AuthDtos.OtpVerifyRequest request) {
        if (!"REGISTRATION".equalsIgnoreCase(request.getPurpose())) {
            return false;
        }
        String inputCode = request.getOtpCode() != null ? request.getOtpCode().trim() : "";

        return emailVerificationRepository.findTopByEmailAndPurposeAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                request.getEmail().toLowerCase().trim(), request.getPurpose(), LocalDateTime.now())
                .map(v -> {
                    v.setAttemptsCount(v.getAttemptsCount() + 1);
                    if (v.getAttemptsCount() > 5) {
                        emailVerificationRepository.save(v);
                        return false;
                    }
                    if (v.getOtpCode().equals(inputCode)) {
                        v.setIsUsed(true);
                        emailVerificationRepository.save(v);
                        userRepository.findByEmail(request.getEmail().toLowerCase().trim()).ifPresent(u -> {
                            u.setIsVerified(true);
                            userRepository.save(u);
                            if ("REGISTRATION".equalsIgnoreCase(request.getPurpose())) {
                                emailNotificationService.sendWelcomeEmail(u.getEmail(), u.getFullName(), u.getRole());
                                if (notificationService != null) {
                                    notificationService.createForRole("ADMIN", "USER_REGISTERED",
                                            "New verified user",
                                            u.getFullName() + " (" + u.getEmail() + ") completed registration.",
                                            "/admin-users");
                                }
                            }
                        });
                        return true;
                    }
                    emailVerificationRepository.save(v);
                    return false;
                }).orElse(false);
    }

    @Transactional
    public void forgotPassword(String email) {
        User user = userRepository.findByEmail(email.toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("No account found with email: " + email));

        String otp = generateAndSaveOtp(user.getEmail(), "PASSWORD_RESET");
        emailNotificationService.sendPasswordResetOtp(user.getEmail(), user.getFullName(), otp);
    }

    @Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        User user = userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("No account found with this email."));

        String inputCode = request.getOtpCode() != null ? request.getOtpCode().trim() : "";
        boolean otpValid = emailVerificationRepository
                .findTopByEmailAndPurposeAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        request.getEmail().toLowerCase().trim(), "PASSWORD_RESET", LocalDateTime.now())
                .map(v -> {
                    v.setAttemptsCount(v.getAttemptsCount() + 1);
                    if (v.getAttemptsCount() > 5) {
                        emailVerificationRepository.save(v);
                        return false;
                    }
                    if (v.getOtpCode().equals(inputCode)) {
                        v.setIsUsed(true);
                        emailVerificationRepository.save(v);
                        return true;
                    }
                    emailVerificationRepository.save(v);
                    return false;
                }).orElse(false);

        if (!otpValid) {
            throw new IllegalArgumentException("Invalid or expired OTP code.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public void resendOtp(String email, String purpose) {
        String cleanEmail = email.toLowerCase().trim();
        User user = userRepository.findByEmail(cleanEmail).orElse(null);
        if (user == null) {
            throw new IllegalArgumentException("No account found with this email.");
        }
        String name = user.getFullName();

        if ("PASSWORD_RESET".equals(purpose)) {
            if (user == null) {
                throw new IllegalArgumentException("No account found with this email.");
            }
            String otp = generateAndSaveOtp(cleanEmail, purpose);
            emailNotificationService.sendPasswordResetOtp(cleanEmail, name, otp);
        } else if ("REGISTRATION".equalsIgnoreCase(purpose) && !Boolean.TRUE.equals(user.getIsVerified())) {
            String otp = generateAndSaveOtp(cleanEmail, "REGISTRATION");
            emailNotificationService.sendRegistrationOtp(cleanEmail, name, otp);
        } else {
            throw new IllegalArgumentException("Unsupported or unavailable verification purpose.");
        }
    }

    @Transactional
    public AuthDtos.AuthResponse updateRole(AuthDtos.RoleSelectionRequest request, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("No authenticated account found."));

        String newRole = request.getRole() != null ? request.getRole().toUpperCase().trim() : "";
        if (!"CANDIDATE".equals(newRole) && !"RECRUITER".equals(newRole)) {
            throw new IllegalArgumentException("Role must be CANDIDATE or RECRUITER.");
        }
        if ("ADMIN".equals(user.getRole())) {
            throw new IllegalArgumentException("Administrator roles cannot be changed through onboarding.");
        }

        user.setRole(newRole);
        final User savedUser = userRepository.save(user);

        Long candidateId = null;
        Long recruiterId = null;
        Long companyId = null;
        String companyName = null;

        if ("CANDIDATE".equals(newRole)) {
            Candidate candidate = candidateRepository.findByUser(savedUser).orElseGet(() -> {
                Candidate c = new Candidate();
                c.setUser(savedUser);
                c.setTitle("Software Candidate");
                return c;
            });
            if (request.getDegree() != null || request.getCollege() != null) {
                String eduJson = String.format("[{\"degree\":\"%s\",\"institution\":\"%s\",\"graduationYear\":\"%s\",\"cgpa\":\"%s\"}]",
                        request.getDegree() != null ? request.getDegree().replace("\"", "\\\"") : "",
                        request.getCollege() != null ? request.getCollege().replace("\"", "\\\"") : "",
                        request.getGraduationYear() != null ? request.getGraduationYear().toString() : "",
                        request.getCgpa() != null ? request.getCgpa().replace("\"", "\\\"") : "");
                candidate.setEducationJson(eduJson);
            }
            candidate = candidateRepository.save(candidate);
            candidateId = candidate.getId();
        } else if ("RECRUITER".equals(newRole)) {
            String cName = (request.getCompanyName() != null && !request.getCompanyName().isBlank())
                    ? request.getCompanyName().trim() : "Hiring Organization";
            boolean[] createdNewCompany = { false };
            Company company = companyRepository.findByName(cName).orElseGet(() -> {
                createdNewCompany[0] = true;
                Company nc = new Company();
                nc.setName(cName);
                nc.setIndustry(hasText(request.getIndustry()) ? request.getIndustry().trim() : "Technology & Software");
                return companyRepository.save(nc);
            });
            boolean canEditCompany = createdNewCompany[0] || recruiterRepository.findByCompanyId(company.getId()).size() <= 1;
            if (canEditCompany) {
                if (hasText(request.getCompanyWebsite())) company.setWebsite(request.getCompanyWebsite().trim());
                if (hasText(request.getCompanyLocation())) company.setLocation(request.getCompanyLocation().trim());
                if (hasText(request.getIndustry())) company.setIndustry(request.getIndustry().trim());
                if (hasText(request.getCompanyDescription())) company.setDescription(request.getCompanyDescription().trim());
                if (hasText(request.getCompanyLogoUrl())) company.setLogoUrl(request.getCompanyLogoUrl().trim());
                company = companyRepository.save(company);
            }
            final Company savedCompany = company;
            companyId = savedCompany.getId();
            companyName = savedCompany.getName();

            Recruiter recruiter = recruiterRepository.findByUser(savedUser).orElseGet(() -> {
                Recruiter r = new Recruiter();
                r.setUser(savedUser);
                r.setCompany(savedCompany);
                return r;
            });
            recruiter.setCompany(savedCompany);
            if (hasText(request.getDesignation())) recruiter.setTitle(request.getDesignation().trim());
            if (hasText(request.getPhone())) {
                validatePhoneNumber(request.getPhone());
                recruiter.setPhone(request.getPhone().trim());
            }
            if (hasText(request.getCompanyEmail())) recruiter.setCompanyEmail(request.getCompanyEmail().trim().toLowerCase());
            recruiter = recruiterRepository.save(recruiter);
            recruiterId = recruiter.getId();
        }

        String token = tokenProvider.generateToken(savedUser.getEmail(), savedUser.getId(), savedUser.getRole(), savedUser.getFullName());
        AuthDtos.AuthResponse response = new AuthDtos.AuthResponse(token, savedUser.getId(), savedUser.getEmail(), savedUser.getFullName(), savedUser.getRole());
        response.setCandidateId(candidateId);
        response.setRecruiterId(recruiterId);
        response.setCompanyId(companyId);
        response.setCompanyName(companyName);
        return response;
    }

    private String generateAndSaveOtp(String email, String purpose) {
        LocalDateTime now = LocalDateTime.now();
        emailVerificationRepository.findTopByEmailAndPurposeOrderByCreatedAtDesc(email, purpose)
                .ifPresent(latest -> {
                    if (latest.getCreatedAt() != null && latest.getCreatedAt().isAfter(now.minusSeconds(60))) {
                        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                                "Please wait 60 seconds before requesting another verification code.");
                    }
                });
        if (emailVerificationRepository.countByEmailAndPurposeAndCreatedAtAfter(email, purpose, now.minusMinutes(15)) >= 5) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification code requests. Please try again in 15 minutes.");
        }
        List<EmailVerification> activeOtps = emailVerificationRepository.findByEmailAndPurposeAndIsUsedFalse(email, purpose);
        if (activeOtps != null && !activeOtps.isEmpty()) {
            activeOtps.forEach(existing -> existing.setIsUsed(true));
            emailVerificationRepository.saveAll(activeOtps);
        }

        String otp = String.valueOf(100000 + SECURE_RANDOM.nextInt(900000));
        EmailVerification verification = new EmailVerification();
        verification.setEmail(email);
        verification.setOtpCode(otp);
        verification.setPurpose(purpose);
        verification.setCreatedAt(now);
        verification.setExpiresAt(now.plusMinutes(15));
        emailVerificationRepository.save(verification);
        return otp;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public static void validatePhoneNumber(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw new IllegalArgumentException("Mobile phone number is required.");
        }
        String cleanDigits = rawPhone.replaceAll("\\D", "");
        if (cleanDigits.length() < 10) {
            throw new IllegalArgumentException("Invalid phone number: Must be at least 10 digits (received " + cleanDigits.length() + " digits). Short numbers like 12345 are not accepted.");
        }
        if (cleanDigits.length() > 15) {
            throw new IllegalArgumentException("Invalid phone number: Cannot exceed 15 digits.");
        }
        // Reject all identical digits (e.g. 0000000000, 1111111111, 9999999999)
        if (cleanDigits.matches("^(\\d)\\1+$")) {
            throw new IllegalArgumentException("Invalid mobile phone number: Cannot consist of all identical digits.");
        }
        // Reject common dummy test sequences (1234567890, 1234567891, 9876543210, etc.)
        String[] dummySequences = {
            "1234567890", "1234567891", "1234567892", "0123456789",
            "9876543210", "9876543211", "0987654321", "2345678901", "3456789012"
        };
        for (String seq : dummySequences) {
            if (cleanDigits.contains(seq)) {
                throw new IllegalArgumentException("Dummy sequential numbers like " + seq + " are not allowed. Please enter your real mobile number.");
            }
        }
        // If Indian number (+91 or 10 digits starting with 6-9)
        if (rawPhone.trim().startsWith("+91") || (cleanDigits.length() == 10 && !rawPhone.trim().startsWith("+"))) {
            String tenDigits = cleanDigits.length() > 10 ? cleanDigits.substring(cleanDigits.length() - 10) : cleanDigits;
            if (tenDigits.length() != 10 || !tenDigits.matches("^[6-9]\\d{9}$")) {
                throw new IllegalArgumentException("Indian mobile numbers must be 10 digits starting with 6, 7, 8, or 9.");
            }
        }
    }
}
