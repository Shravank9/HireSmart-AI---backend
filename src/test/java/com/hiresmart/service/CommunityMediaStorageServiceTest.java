package com.hiresmart.service;

import com.hiresmart.storage.CloudflareR2StorageProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CommunityMediaStorageServiceTest {
    private final CommunityMediaStorageService storageService =
            new CommunityMediaStorageService(new CloudflareR2StorageProvider(null, "smart-recruitment-files"));

    @Test
    void rejectsUnsupportedContentEvenWhenClientClaimsItIsAnImage() {
        MockMultipartFile file = new MockMultipartFile(
                "media", "picture.png", "image/png", new byte[] { 0x25, 0x50, 0x44, 0x46 });

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> storageService.uploadImage(file, 1L));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void rejectsFilesAboveFiveMegabytes() {
        MockMultipartFile file = new MockMultipartFile(
                "media", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> storageService.uploadImage(file, 1L));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void refusesToUploadValidImageWhenPrivateStorageIsUnavailable() {
        byte[] pngHeader = new byte[] {
                (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
        };
        MockMultipartFile file = new MockMultipartFile(
                "media", "picture.png", "image/png", pngHeader);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> storageService.uploadImage(file, 1L));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }
}
