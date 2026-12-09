package com.hiresmart.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public static class RegisterRequest {
        @NotBlank @Email
        private String email;
        @NotBlank @Size(min = 6)
        private String password;
        private String fullName;
        private String firstName;
        private String lastName;
        private String phone;
        @NotBlank
        private String role;
        private String companyName;
        private String companyWebsite;
        private String industry;
        private Integer vacanciesCount;
        private String degree;
        private String college;
        private Integer graduationYear;
        private String cgpa;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getFullName() {
            if (fullName != null && !fullName.isBlank()) return fullName;
            if (firstName != null || lastName != null) {
                return ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
            }
            return "User";
        }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getFirstName() { return firstName; }
        public void setFirstName(String firstName) { this.firstName = firstName; }
        public String getLastName() { return lastName; }
        public void setLastName(String lastName) { this.lastName = lastName; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getCompanyName() { return companyName; }
        public void setCompanyName(String companyName) { this.companyName = companyName; }
        public String getCompanyWebsite() { return companyWebsite; }
        public void setCompanyWebsite(String companyWebsite) { this.companyWebsite = companyWebsite; }
        public String getIndustry() { return industry; }
        public void setIndustry(String industry) { this.industry = industry; }
        public Integer getVacanciesCount() { return vacanciesCount; }
        public void setVacanciesCount(Integer vacanciesCount) { this.vacanciesCount = vacanciesCount; }
        public String getDegree() { return degree; }
        public void setDegree(String degree) { this.degree = degree; }
        public String getCollege() { return college; }
        public void setCollege(String college) { this.college = college; }
        public Integer getGraduationYear() { return graduationYear; }
        public void setGraduationYear(Integer graduationYear) { this.graduationYear = graduationYear; }
        public String getCgpa() { return cgpa; }
        public void setCgpa(String cgpa) { this.cgpa = cgpa; }
    }

    public static class LoginRequest {
        @NotBlank @Email
        private String email;
        @NotBlank
        private String password;
        private String deviceModel;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getDeviceModel() { return deviceModel; }
        public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }
    }

    public static class OtpVerifyRequest {
        @NotBlank @Email
        private String email;
        @NotBlank
        private String otpCode;
        @NotBlank
        private String purpose;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getOtpCode() { return otpCode; }
        public void setOtpCode(String otpCode) { this.otpCode = otpCode; }
        public String getPurpose() { return purpose; }
        public void setPurpose(String purpose) { this.purpose = purpose; }
    }

    public static class ForgotPasswordRequest {
        @NotBlank @Email
        private String email;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }

    public static class ResetPasswordRequest {
        @NotBlank @Email
        private String email;
        @NotBlank
        private String otpCode;
        @NotBlank @Size(min = 6)
        private String newPassword;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getOtpCode() { return otpCode; }
        public void setOtpCode(String otpCode) { this.otpCode = otpCode; }
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    }

    public static class ResendOtpRequest {
        @NotBlank @Email
        private String email;
        @NotBlank
        private String purpose;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPurpose() { return purpose; }
        public void setPurpose(String purpose) { this.purpose = purpose; }
    }

    public static class SendLoginOtpRequest {
        @NotBlank @Email
        private String email;
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }

    public static class VerifyLoginOtpRequest {
        @NotBlank @Email
        private String email;
        @NotBlank
        private String otpCode;
        private String deviceModel;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getOtpCode() { return otpCode; }
        public void setOtpCode(String otpCode) { this.otpCode = otpCode; }
        public String getDeviceModel() { return deviceModel; }
        public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }
    }

    public static class GoogleAuthRequest {
        @NotBlank
        private String credential;
        private String role;
        private String deviceModel;

        public String getCredential() { return credential; }
        public void setCredential(String credential) { this.credential = credential; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getDeviceModel() { return deviceModel; }
        public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }
    }

    public static class AuthResponse {
        private String token;
        private Long userId;
        private String email;
        private String fullName;
        private String role;
        private String avatarUrl;
        private Long candidateId;
        private Long recruiterId;
        private Long companyId;
        private String companyName;
        private boolean newUser;

        public AuthResponse(String token, Long userId, String email, String fullName, String role) {
            this.token = token;
            this.userId = userId;
            this.email = email;
            this.fullName = fullName;
            this.role = role;
        }

        public String getToken() { return token; }
        public Long getUserId() { return userId; }
        public String getEmail() { return email; }
        public String getFullName() { return fullName; }
        public String getRole() { return role; }
        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
        public Long getCandidateId() { return candidateId; }
        public void setCandidateId(Long candidateId) { this.candidateId = candidateId; }
        public Long getRecruiterId() { return recruiterId; }
        public void setRecruiterId(Long recruiterId) { this.recruiterId = recruiterId; }
        public Long getCompanyId() { return companyId; }
        public void setCompanyId(Long companyId) { this.companyId = companyId; }
        public String getCompanyName() { return companyName; }
        public void setCompanyName(String companyName) { this.companyName = companyName; }
        public boolean isNewUser() { return newUser; }
        public void setNewUser(boolean newUser) { this.newUser = newUser; }
    }

    public static class RoleSelectionRequest {
        @NotBlank
        private String role;
        private String companyName;
        private String designation;
        private String phone;
        private String companyEmail;
        private String companyWebsite;
        private String companyLocation;
        private String industry;
        private String companyDescription;
        private String companyLogoUrl;
        private String degree;
        private String college;
        private Integer graduationYear;
        private String cgpa;

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getCompanyName() { return companyName; }
        public void setCompanyName(String companyName) { this.companyName = companyName; }
        public String getDesignation() { return designation; }
        public void setDesignation(String designation) { this.designation = designation; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getCompanyEmail() { return companyEmail; }
        public void setCompanyEmail(String companyEmail) { this.companyEmail = companyEmail; }
        public String getCompanyWebsite() { return companyWebsite; }
        public void setCompanyWebsite(String companyWebsite) { this.companyWebsite = companyWebsite; }
        public String getCompanyLocation() { return companyLocation; }
        public void setCompanyLocation(String companyLocation) { this.companyLocation = companyLocation; }
        public String getIndustry() { return industry; }
        public void setIndustry(String industry) { this.industry = industry; }
        public String getCompanyDescription() { return companyDescription; }
        public void setCompanyDescription(String companyDescription) { this.companyDescription = companyDescription; }
        public String getCompanyLogoUrl() { return companyLogoUrl; }
        public void setCompanyLogoUrl(String companyLogoUrl) { this.companyLogoUrl = companyLogoUrl; }
        public String getDegree() { return degree; }
        public void setDegree(String degree) { this.degree = degree; }
        public String getCollege() { return college; }
        public void setCollege(String college) { this.college = college; }
        public Integer getGraduationYear() { return graduationYear; }
        public void setGraduationYear(Integer graduationYear) { this.graduationYear = graduationYear; }
        public String getCgpa() { return cgpa; }
        public void setCgpa(String cgpa) { this.cgpa = cgpa; }
    }

    public static class NotifyLoginRequest {
        private String email;
        private String fullName;
        private String role;
        private String deviceModel;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getDeviceModel() { return deviceModel; }
        public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }
    }

    public static class ProfileUpdatedNotificationRequest {
        private String email;
        private String fullName;
        private java.util.List<String> updatedFields;
        private String deviceModel;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public java.util.List<String> getUpdatedFields() { return updatedFields; }
        public void setUpdatedFields(java.util.List<String> updatedFields) { this.updatedFields = updatedFields; }
        public String getDeviceModel() { return deviceModel; }
        public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }
    }
}
