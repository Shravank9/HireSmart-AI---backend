package com.hiresmart.service;

import com.hiresmart.storage.ObjectStorageProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.UUID;

@Service
public class CommunityMediaStorageService {
    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = new byte[] {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };

    private final ObjectStorageProvider storageProvider;

    @Autowired
    public CommunityMediaStorageService(ObjectStorageProvider storageProvider) {
        this.storageProvider = storageProvider;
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
        if (!storageProvider.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Community image storage is not configured.");
        }

        String extension = switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> "webp";
        };
        String storageKey = "community/posts/" + postId + "/" + UUID.randomUUID() + "." + extension;
        try {
            storageProvider.putObject(storageKey, content, contentType);
        } catch (Exception e) {
            throw new IllegalStateException("Community image upload to private object storage failed.", e);
        }
        return new UploadResult(storageKey, contentType);
    }

    public DownloadResult downloadImage(String storageKey, String contentType) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Community image was not found.");
        }
        if (!storageProvider.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Community image storage is not configured.");
        }
        try {
            byte[] content = storageProvider.getObject(storageKey);
            return new DownloadResult(content, contentType);
        } catch (Exception e) {
            throw new IllegalStateException("Community image could not be retrieved from private object storage.", e);
        }
    }

    public void deleteImage(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || !storageProvider.isAvailable()) {
            return;
        }
        try {
            storageProvider.deleteObject(storageKey);
        } catch (Exception ignored) {}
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
