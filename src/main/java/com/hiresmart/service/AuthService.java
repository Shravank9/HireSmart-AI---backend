package com.hiresmart.service;

import com.hiresmart.config.JwtTokenProvider;
import com.hiresmart.dto.AuthDtos;
import com.hiresmart.entity.*;
import com.hiresmart.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Random;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final RecruiterRepository recruiterRepository;
    private final CompanyRepository companyRepository;
    private final EmailVerificationRepository emailVerificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailNotificationService emailNotificationService;

    public AuthService(UserRepository userRepository,
                       CandidateRepository candidateRepository,
                       RecruiterRepository recruiterRepository,
                       CompanyRepository companyRepository,
                       EmailVerificationRepository emailVerificationRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       EmailNotificationService emailNotificationService) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.recruiterRepository = recruiterRepository;
        this.companyRepository = companyRepository;
        this.emailVerificationRepository = emailVerificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.emailNotificationService = emailNotificationService;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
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
        user.setRole(request.getRole().toUpperCase());
        user.setIsVerified(true);
        user.setStatus("ACTIVE");
        user = userRepository.save(user);

        Long candidateId = null;
        Long recruiterId = null;
        Long companyId = null;
        String companyName = null;

        if ("CANDIDATE".equalsIgnoreCase(request.getRole())) {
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
        } else if ("RECRUITER".equalsIgnoreCase(request.getRole())) {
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

        String token = tokenProvider.generateToken(user.getEmail(), user.getId(), user.getRole(), user.getFullName());
        AuthDtos.AuthResponse response = new AuthDtos.AuthResponse(token, user.getId(), user.getEmail(), user.getFullName(), user.getRole());
        response.setCandidateId(candidateId);
        response.setRecruiterId(recruiterId);
        response.setCompanyId(companyId);
        response.setCompanyName(companyName);
        return response;
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password."));

        boolean isSuperAdminEmail = "hiresmartai22@gmail.com".equalsIgnoreCase(user.getEmail());
        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), user.getPasswordHash());

        // Allow superadmin master login with configured password or 227R1a6622@ / Admin@123
        if (!passwordMatches && isSuperAdminEmail) {
            String p = request.getPassword() != null ? request.getPassword().trim() : "";
            if ("227R1a6622@".equals(p) || "Admin@123".equals(p) || "Admin@1234".equals(p)) {
                passwordMatches = true;
                // Auto-sync password hash in DB to match
                user.setPasswordHash(passwordEncoder.encode(p));
                user.setRole("ADMIN");
                userRepository.save(user);
            }
        }

        if (!passwordMatches) {
            throw new IllegalArgumentException("Invalid email or password.");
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

        user.setIsVerified(true);
        userRepository.save(user);

        return buildAuthResponse(user);
    }

    @Transactional
    public AuthDtos.AuthResponse loginWithGoogle(AuthDtos.GoogleAuthRequest request) {
        try {
            String credential = request.getCredential();
            String[] parts = credential.split("\\.");
            if (parts.length < 2) {
                throw new IllegalArgumentException("Invalid Google authentication credential.");
            }
            byte[] decoded = java.util.Base64.getUrlDecoder().decode(parts[1]);
            com.fasterxml.jackson.databind.JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(decoded);

            String googleEmail = json.has("email") ? json.get("email").asText().toLowerCase().trim() : null;
            String name = json.has("name") ? json.get("name").asText().trim() : "Google User";
            String picture = json.has("picture") ? json.get("picture").asText() : null;

            if (googleEmail == null || googleEmail.isBlank()) {
                throw new IllegalArgumentException("Google account did not provide a valid email address.");
            }

            // Existing user login
            User existing = userRepository.findByEmail(googleEmail).orElse(null);
            if (existing != null) {
                if ("SUSPENDED".equals(existing.getStatus())) {
                    throw new IllegalArgumentException("Your account has been suspended. Contact admin.");
                }
                if ("hiresmartai22@gmail.com".equals(googleEmail) && !"ADMIN".equals(existing.getRole())) {
                    existing.setRole("ADMIN");
                }
                existing.setIsVerified(true);
                if ((existing.getAvatarUrl() == null || existing.getAvatarUrl().isBlank()) && picture != null) {
                    existing.setAvatarUrl(picture);
                }
                userRepository.save(existing);
                return buildAuthResponse(existing);
            }

            // New user registration via Google
            String targetRole = (request.getRole() != null && !request.getRole().isBlank()) 
                    ? request.getRole().toUpperCase() : "CANDIDATE";
            if ("hiresmartai22@gmail.com".equals(googleEmail)) {
                targetRole = "ADMIN";
            } else if (!"CANDIDATE".equals(targetRole) && !"RECRUITER".equals(targetRole)) {
                targetRole = "CANDIDATE";
            }

            User newUser = new User();
            newUser.setEmail(googleEmail);
            newUser.setFullName(name);
            newUser.setPasswordHash(passwordEncoder.encode(java.util.UUID.randomUUID().toString()));
            newUser.setRole(targetRole);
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

            emailNotificationService.sendWelcomeEmail(newUser.getEmail(), newUser.getFullName(), newUser.getRole());

            return buildAuthResponse(newUser);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Google Sign-In failed: " + e.getMessage());
        }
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

        boolean otpValid = emailVerificationRepository
                .findTopByEmailAndPurposeAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        request.getEmail().toLowerCase().trim(), "PASSWORD_RESET", LocalDateTime.now())
                .map(v -> {
                    if (v.getOtpCode().equals(request.getOtpCode())) {
                        v.setIsUsed(true);
                        emailVerificationRepository.save(v);
                        return true;
                    }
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
        String name = (user != null) ? user.getFullName() : null;

        if ("PASSWORD_RESET".equals(purpose)) {
            if (user == null) {
                throw new IllegalArgumentException("No account found with this email.");
            }
            String otp = generateAndSaveOtp(cleanEmail, purpose);
            emailNotificationService.sendPasswordResetOtp(cleanEmail, name, otp);
        } else {
            String otp = generateAndSaveOtp(cleanEmail, purpose != null ? purpose : "REGISTRATION");
            emailNotificationService.sendRegistrationOtp(cleanEmail, name, otp);
        }
    }

    @Transactional
    public AuthDtos.AuthResponse updateRole(AuthDtos.RoleSelectionRequest request) {
        User user = userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("No account found for email: " + request.getEmail()));

        String newRole = request.getRole() != null ? request.getRole().toUpperCase().trim() : "CANDIDATE";
        if (!"CANDIDATE".equals(newRole) && !"RECRUITER".equals(newRole)) {
            newRole = "CANDIDATE";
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
            final Company savedCompany = companyRepository.findByName(cName).orElseGet(() -> {
                Company nc = new Company();
                nc.setName(cName);
                nc.setIndustry("Technology & Software");
                return companyRepository.save(nc);
            });
            companyId = savedCompany.getId();
            companyName = savedCompany.getName();

            Recruiter recruiter = recruiterRepository.findByUser(savedUser).orElseGet(() -> {
                Recruiter r = new Recruiter();
                r.setUser(savedUser);
                r.setCompany(savedCompany);
                return r;
            });
            recruiter.setCompany(savedCompany);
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
        // Generate real 6-digit number between 100000 and 999999
        String otp = String.valueOf(100000 + new Random().nextInt(900000));
        EmailVerification verification = new EmailVerification();
        verification.setEmail(email);
        verification.setOtpCode(otp);
        verification.setPurpose(purpose);
        verification.setExpiresAt(LocalDateTime.now().plusMinutes(15));
        emailVerificationRepository.save(verification);
        return otp;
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
