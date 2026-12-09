package com.hiresmart.service;

import com.hiresmart.entity.Resume;
import com.hiresmart.storage.ObjectStorageProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Base64;
import java.util.UUID;

@Service
public class ResumeStorageService {

    private final ObjectStorageProvider storageProvider;

    @Autowired
    public ResumeStorageService(ObjectStorageProvider storageProvider) {
        this.storageProvider = storageProvider;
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
     * Uploads the resume document to the configured private cloud object storage provider.
     */
    public UploadResult uploadResume(MultipartFile file, Long candidateId, String contentType) throws IOException {
        if (!storageProvider.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Private resume storage is not configured.");
        }
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "resume.pdf";
        String cleanFilename = originalFilename.replaceAll("[^a-zA-Z0-9.-]", "_");
        String storageKey = "resumes/cand_" + candidateId + "_" + UUID.randomUUID().toString().substring(0, 8) + "_" + cleanFilename;

        try {
            byte[] bytes = file.getBytes();
            storageProvider.putObject(storageKey, bytes, contentType);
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
        if (!storageProvider.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Private object storage is not configured for this resume.");
        }
        return storageProvider.getObject(resume.getStorageKey());
    }

    public void deleteResumeObject(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || !storageProvider.isAvailable()) {
            return;
        }
        try {
            storageProvider.deleteObject(storageKey);
        } catch (Exception ignored) {
            // Best-effort cleanup of old cloud object
        }
    }
}
