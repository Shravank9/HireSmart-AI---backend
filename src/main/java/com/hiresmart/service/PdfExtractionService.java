package com.hiresmart.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Retained for backward-compatibility with existing ResumeController.
 * Delegates PDF extraction to Apache PDFBox 3.x.
 * For multi-format support (DOCX/DOC/TXT), use ResumeExtractionService directly.
 */
@Service
public class PdfExtractionService {

    private final ResumeExtractionService resumeExtractionService;

    public PdfExtractionService(ResumeExtractionService resumeExtractionService) {
        this.resumeExtractionService = resumeExtractionService;
    }

    /**
     * Extracts text from any resume file — PDF, DOCX, DOC, or TXT.
     * Uses ResumeExtractionService which applies the right Java library per file type.
     */
    public String extractTextFromPdf(MultipartFile file) throws IOException {
        return resumeExtractionService.extractText(file);
    }

    /**
     * Direct PDFBox extraction from raw bytes (used for internal pipeline operations).
     */
    public String extractFromPdfBytes(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                try {
                    document.setAllSecurityToBeRemoved(true);
                } catch (Exception ignored) {
                    throw new IOException("PDF is password-protected and cannot be read.");
                }
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);
            return (text == null || text.isBlank())
                    ? "[PDF parsed but no selectable text found — may be scanned/image-based]"
                    : text.trim();
        }
    }
}
