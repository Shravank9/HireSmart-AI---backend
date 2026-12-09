package com.hiresmart.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import com.hiresmart.entity.Resume;

import java.io.IOException;
import java.util.UUID;
import java.util.Base64;

@Service
public class ResumeStorageService {

    @Nullable
    private final S3Client s3Client;

    @Value("${cloudflare.r2.bucket-name:${app.r2.bucket:smart-recruitment-files}}")
    private String bucketName;

    public ResumeStorageService(@Autowired(required = false) @Nullable S3Client s3Client) {
        this.s3Client = s3Client;
    }

    public static class UploadResult {
        private final String storageKey;
        private final String storageUrl;

        public UploadResult(String storageKey, String storageUrl) {
            this.storageKey = storageKey;
            this.storageUrl = storageUrl;
        }
        public String getStorageKey() { return storageKey; }
        public String getStorageUrl() { return storageUrl; }
    }

    /**
     * Uploads the resume PDF:
     * Resume files are stored in private Cloudflare R2 object storage.
     */
    public UploadResult uploadResume(MultipartFile file, Long candidateId, String contentType) throws IOException {
        if (s3Client == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Private resume storage is not configured.");
        }
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "resume.pdf";
        String cleanFilename = originalFilename.replaceAll("[^a-zA-Z0-9.-]", "_");
        String storageKey = "resumes/cand_" + candidateId + "_" + UUID.randomUUID().toString().substring(0, 8) + "_" + cleanFilename;

        try {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(storageKey)
                    .contentType(contentType)
                    .contentLength(file.getSize())
                    .build();
            s3Client.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
            return new UploadResult(storageKey, "");
        } catch (Exception e) {
            throw new IllegalStateException("Resume upload to private object storage failed.", e);
        }
    }

    public byte[] downloadResume(Resume resume) {
        String storageUrl = resume.getStorageUrl();
        if (storageUrl != null && storageUrl.startsWith("data:")) {
            int commaIndex = storageUrl.indexOf(',');
            if (commaIndex < 0) {
                throw new IllegalStateException("Stored resume data is invalid.");
            }
            return Base64.getDecoder().decode(storageUrl.substring(commaIndex + 1));
        }
        if (s3Client == null) {
            throw new IllegalStateException("Private object storage is not configured for this resume.");
        }
        return s3Client.getObjectAsBytes(GetObjectRequest.builder()
                .bucket(bucketName)
                .key(resume.getStorageKey())
                .build()).asByteArray();
    }
}
