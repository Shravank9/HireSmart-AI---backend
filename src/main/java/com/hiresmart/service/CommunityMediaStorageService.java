package com.hiresmart.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;

@Service
public class CommunityMediaStorageService {
    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = new byte[] {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };

    @Nullable
    private final S3Client s3Client;

    @Value("${cloudflare.r2.bucket-name:${app.r2.bucket:smart-recruitment-files}}")
    private String bucketName;

    public CommunityMediaStorageService(@Autowired(required = false) @Nullable S3Client s3Client) {
        this.s3Client = s3Client;
    }

    public record UploadResult(String storageKey, String contentType) {}
    public record DownloadResult(byte[] content, String contentType) {}

    public UploadResult uploadImage(MultipartFile file, Long postId) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image to upload.");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Community images must be 5 MB or smaller.");
        }

        byte[] content = file.getBytes();
        String contentType = detectImageType(content);
        if (contentType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG, PNG, and WebP images are supported.");
        }
        if (file.getContentType() != null && !file.getContentType().isBlank()
                && !contentType.equalsIgnoreCase(file.getContentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded image content does not match its file type.");
        }
        if (s3Client == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Community image storage is not configured.");
        }

        String extension = switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> "webp";
        };
        String storageKey = "community/posts/" + postId + "/" + UUID.randomUUID() + "." + extension;
        try {
            s3Client.putObject(PutObjectRequest.builder()
                            .bucket(bucketName)
                            .key(storageKey)
                            .contentType(contentType)
                            .contentLength((long) content.length)
                            .build(),
                    RequestBody.fromBytes(content));
        } catch (Exception e) {
            throw new IllegalStateException("Community image upload to private object storage failed.", e);
        }
        return new UploadResult(storageKey, contentType);
    }

    public DownloadResult downloadImage(String storageKey, String contentType) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Community image was not found.");
        }
        if (s3Client == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Community image storage is not configured.");
        }
        try {
            byte[] content = s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(storageKey)
                    .build()).asByteArray();
            return new DownloadResult(content, contentType);
        } catch (Exception e) {
            throw new IllegalStateException("Community image could not be retrieved from private object storage.", e);
        }
    }

    private String detectImageType(byte[] content) {
        if (content.length >= PNG_SIGNATURE.length && startsWith(content, PNG_SIGNATURE)) {
            return "image/png";
        }
        if (content.length >= 3 && content[0] == (byte) 0xff && content[1] == (byte) 0xd8
                && content[2] == (byte) 0xff) {
            return "image/jpeg";
        }
        if (content.length >= 12 && content[0] == 'R' && content[1] == 'I'
                && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E'
                && content[10] == 'B' && content[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        for (int i = 0; i < signature.length; i++) {
            if (content[i] != signature[i]) return false;
        }
        return true;
    }
}
