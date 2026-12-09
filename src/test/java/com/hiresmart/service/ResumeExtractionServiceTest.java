package com.hiresmart.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResumeExtractionServiceTest {
    private final ResumeExtractionService extractionService = new ResumeExtractionService();

    @Test
    void acceptsPdfWhoseExtensionAndSignatureMatch() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/octet-stream", "%PDF-1.7".getBytes());

        assertEquals("application/pdf", extractionService.validateUpload(file));
    }

    @Test
    void rejectsContentThatDoesNotMatchTheResumeExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "not a PDF".getBytes());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> extractionService.validateUpload(file));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void rejectsResumeFilesLargerThanFifteenMegabytes() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", new byte[15 * 1024 * 1024 + 1]);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> extractionService.validateUpload(file));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void rejectsPdfFilesThatCannotBeParsed() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.7 invalid".getBytes());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> extractionService.extractText(file));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }
}
