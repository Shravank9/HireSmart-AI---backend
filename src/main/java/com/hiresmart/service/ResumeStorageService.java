package com.hiresmart.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import com.hiresmart.entity.Resume;

import java.io.IOException;
import java.util.Base64;
import java.util.UUID;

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
     * 1. If Cloudflare R2 is configured, streams directly to Cloudflare R2 Cloud Object Storage.
     * 2. If R2 is not configured, encodes directly to a Cloud Base64 Data URI for storage in TiDB Cloud MySQL.
     * 3. NEVER writes or stores files to the local PC disk.
     */
    public UploadResult uploadResume(MultipartFile file, Long candidateId) throws IOException {
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "resume.pdf";
        String cleanFilename = originalFilename.replaceAll("[^a-zA-Z0-9.-]", "_");
        String storageKey = "resumes/cand_" + candidateId + "_" + UUID.randomUUID().toString().substring(0, 8) + "_" + cleanFilename;

        // 1. If Cloudflare R2 S3Client is configured, upload directly to Cloudflare R2 in cloud
        if (s3Client != null) {
            try {
                PutObjectRequest putRequest = PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(storageKey)
                        .contentType(file.getContentType() != null ? file.getContentType() : "application/pdf")
                        .contentLength(file.getSize())
                        .build();

                s3Client.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
                
                return new UploadResult(storageKey, "");
            } catch (Exception e) {
                throw new IllegalStateException("Resume upload to private object storage failed.", e);
            }
        }

        // 2. Cloud Fallback: Convert to Base64 Data URI to store in TiDB Cloud MySQL (Zero local disk storage)
        String mimeType = file.getContentType() != null && !file.getContentType().isBlank() 
                ? file.getContentType() 
                : "application/pdf";
        String base64Data = Base64.getEncoder().encodeToString(file.getBytes());
        String cloudDataUrl = "data:" + mimeType + ";base64," + base64Data;

        System.out.println("☁️ [Cloud Database Storage] Saved to TiDB Cloud (0 bytes stored on local PC disk).");
        return new UploadResult(storageKey, cloudDataUrl);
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
