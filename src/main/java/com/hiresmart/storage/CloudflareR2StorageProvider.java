package com.hiresmart.storage;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Cloudflare R2 (S3-compatible) implementation of {@link ObjectStorageProvider}.
 */
@Service
public class CloudflareR2StorageProvider implements ObjectStorageProvider {

    @Nullable
    private final S3Client s3Client;

    private final String bucketName;

    @Autowired
    public CloudflareR2StorageProvider(
            @Autowired(required = false) @Nullable S3Client s3Client,
            @Value("${cloudflare.r2.bucket-name:${app.r2.bucket:smart-recruitment-files}}") String bucketName) {
        this.s3Client = s3Client;
        this.bucketName = bucketName;
    }

    @Override
    public boolean isAvailable() {
        return s3Client != null;
    }

    @Override
    public String getProviderName() {
        return "Cloudflare R2";
    }

    @Override
    public void putObject(String key, byte[] content, String contentType) {
        if (s3Client == null) {
            throw new IllegalStateException("Cloudflare R2 storage client is not configured.");
        }
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .contentLength((long) content.length)
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(content));
    }

    @Override
    public byte[] getObject(String key) {
        if (s3Client == null) {
            throw new IllegalStateException("Cloudflare R2 storage client is not configured.");
        }
        return s3Client.getObjectAsBytes(GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build()).asByteArray();
    }

    @Override
    public void deleteObject(String key) {
        if (s3Client == null || key == null || key.isBlank()) {
            return;
        }
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build());
    }
}
