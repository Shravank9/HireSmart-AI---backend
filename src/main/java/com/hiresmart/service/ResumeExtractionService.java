package com.hiresmart.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.tika.Tika;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java-only resume document text extraction service.
 *
 * Priority order:
 *   1. Apache PDFBox 3.x  — for PDF files (fastest, most accurate for structured PDFs)
 *   2. Apache POI poi-ooxml — for DOCX (Office Open XML) files
 *   3. Apache POI poi-scratchpad — for legacy DOC (Office 97-2003) files
 *   4. Apache Tika AutoDetectParser — universal fallback for all other MIME types
 *
 * No Python, no external microservice.
 */
@Service
public class ResumeExtractionService {

    // Supported MIME types
    private static final List<String> PDF_TYPES  = List.of("application/pdf");
    private static final List<String> DOCX_TYPES = List.of(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    private static final List<String> DOC_TYPES  = List.of("application/msword");

    // =========================================================
    // Public entry point
    // =========================================================

    /**
     * Extracts plain text from a resume file (PDF / DOCX / DOC / TXT / ODT).
     *
     * @param file Spring MultipartFile received from the upload endpoint
     * @return Extracted plain-text content (never null, may be a warning message)
     * @throws IOException if the byte[] cannot be read from the file
     */
    public String extractText(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String contentType = detectContentType(file, bytes);

        try {
            if (PDF_TYPES.contains(contentType)) {
                return extractFromPdf(bytes);
            } else if (DOCX_TYPES.contains(contentType)) {
                return extractFromDocx(bytes);
            } else if (DOC_TYPES.contains(contentType)) {
                return extractFromDoc(bytes);
            } else {
                // Tika universal fallback — handles ODT, RTF, TXT, HTML, etc.
                return extractWithTika(bytes, contentType);
            }
        } catch (Exception e) {
            // Log and return a recoverable message rather than breaking the upload flow
            System.err.println("[ResumeExtractionService] Extraction error (" + contentType + "): " + e.getMessage());
            return "Resume text extraction encountered an error (" + e.getMessage() + "). " +
                   "Manual review required. File: " + file.getOriginalFilename();
        }
    }

    // =========================================================
    // PDF — Apache PDFBox 3.x
    // =========================================================

    private String extractFromPdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                // Try with empty password first (many "protected" PDFs use empty owner passwords)
                try {
                    document.setAllSecurityToBeRemoved(true);
                } catch (Exception ignored) {
                    throw new IOException("PDF is encrypted and cannot be read without the password.");
                }
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setAddMoreFormatting(false);
            String text = stripper.getText(document);
            if (text == null || text.isBlank()) {
                return "[PDF parsed but no selectable text found — document may be scanned or image-based. " +
                       "Consider re-uploading a text-searchable PDF.]";
            }
            return text.trim();
        }
    }

    // =========================================================
    // DOCX — Apache POI poi-ooxml
    // =========================================================

    private String extractFromDocx(byte[] bytes) throws IOException {
        try (InputStream is = new ByteArrayInputStream(bytes);
             XWPFDocument doc = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            String text = extractor.getText();
            if (text == null || text.isBlank()) {
                return "[DOCX parsed but contained no readable text content.]";
            }
            return text.trim();
        }
    }

    // =========================================================
    // DOC — Apache POI poi-scratchpad (legacy Word 97–2003)
    // =========================================================

    private String extractFromDoc(byte[] bytes) throws IOException {
        try (InputStream is = new ByteArrayInputStream(bytes);
             HWPFDocument doc = new HWPFDocument(is);
             WordExtractor extractor = new WordExtractor(doc)) {
            String[] paragraphs = extractor.getParagraphText();
            String text = String.join("\n", paragraphs).trim();
            if (text.isBlank()) {
                return "[DOC parsed but contained no readable text content.]";
            }
            return text;
        }
    }

    // =========================================================
    // Universal fallback — Apache Tika AutoDetectParser
    // =========================================================

    private String extractWithTika(byte[] bytes, String contentType) {
        try (InputStream is = new ByteArrayInputStream(bytes)) {
            // BodyContentHandler with -1 = no character limit
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();
            AutoDetectParser parser = new AutoDetectParser();
            parser.parse(is, handler, metadata, context);
            String text = handler.toString().trim();
            if (text.isBlank()) {
                // Tika simple text extraction fallback
                Tika tika = new Tika();
                text = tika.parseToString(new ByteArrayInputStream(bytes));
            }
            return text.isBlank()
                    ? "[Document parsed (" + contentType + ") but no readable text was found.]"
                    : text.trim();
        } catch (Exception e) {
            System.err.println("[Tika] Parsing failed: " + e.getMessage());
            return "[Unable to extract text from document type: " + contentType + ". Error: " + e.getMessage() + "]";
        }
    }

    // =========================================================
    // MIME type detection
    // =========================================================

    private String detectContentType(MultipartFile file, byte[] bytes) {
        // 1. Trust the declared content type if it is specific
        String declared = file.getContentType();
        if (declared != null && !declared.isBlank()
                && !declared.equals("application/octet-stream")
                && !declared.equals("binary/octet-stream")) {
            return declared.toLowerCase().trim();
        }
        // 2. Sniff from magic bytes if content-type is generic/unknown
        return sniffMimeType(bytes, file.getOriginalFilename());
    }

    private String sniffMimeType(byte[] bytes, String filename) {
        // PDF magic: %PDF
        if (bytes.length >= 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F') {
            return "application/pdf";
        }
        // DOCX / XLSX / PPTX — ZIP-based OPC container
        if (bytes.length >= 4 && bytes[0] == 'P' && bytes[1] == 'K' && bytes[2] == 0x03 && bytes[3] == 0x04) {
            if (filename != null && filename.toLowerCase().endsWith(".docx")) {
                return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            }
        }
        // Legacy DOC — Compound Document File Format (D0 CF 11 E0)
        if (bytes.length >= 4
                && (bytes[0] & 0xFF) == 0xD0 && (bytes[1] & 0xFF) == 0xCF
                && (bytes[2] & 0xFF) == 0x11 && (bytes[3] & 0xFF) == 0xE0) {
            return "application/msword";
        }
        // Fall back to extension
        if (filename != null) {
            String lower = filename.toLowerCase();
            if (lower.endsWith(".pdf"))  return "application/pdf";
            if (lower.endsWith(".docx")) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            if (lower.endsWith(".doc"))  return "application/msword";
            if (lower.endsWith(".txt"))  return "text/plain";
            if (lower.endsWith(".rtf"))  return "application/rtf";
            if (lower.endsWith(".odt"))  return "application/vnd.oasis.opendocument.text";
        }
        return "application/octet-stream";
    }

    // =========================================================
    // Structured field extraction helpers
    // (called by AiResumeAnalysisService for deeper NLP parsing)
    // =========================================================

    /**
     * Extracts email addresses from raw text.
     */
    public String extractEmail(String text) {
        Matcher m = Pattern.compile("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,6}").matcher(text);
        return m.find() ? m.group() : "";
    }

    /**
     * Extracts Indian / international phone numbers from raw text.
     */
    public String extractPhone(String text) {
        Matcher m = Pattern.compile(
                "(?:(?:\\+91|91|0)?[\\s\\-]?)?[6-9]\\d{9}|" +
                "(?:\\+?\\d{1,3}[\\s\\-]?)?(?:\\(?\\d{3}\\)?[\\s\\-]?)\\d{3}[\\s\\-]?\\d{4}"
        ).matcher(text);
        return m.find() ? m.group().trim() : "";
    }

    /**
     * Extracts candidate name heuristically from the first non-email, non-phone line.
     */
    public String extractName(String text) {
        if (text == null || text.isBlank()) return "Candidate";
        String[] lines = text.split("\\r?\\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.length() >= 3 && t.length() <= 50
                    && !t.contains("@")
                    && !t.matches(".*\\d{5,}.*")
                    && !t.toLowerCase().matches(".*(resume|curriculum|vitae|cv|profile).*")
                    && t.matches("[A-Za-z .'-]+")) {
                return t;
            }
        }
        return "Candidate";
    }

    /**
     * Extracts years of experience heuristically from the resume text.
     * Returns 0 if no experience statement is found (treat as fresher).
     */
    public int extractYearsOfExperience(String text) {
        if (text == null) return 0;
        // Patterns like "5+ years", "3 years of experience", "7 yrs"
        Matcher m = Pattern.compile(
                "(\\d+)\\s*\\+?\\s*(?:years?|yrs?|yr)\\s*(?:of\\s*)?(?:experience|exp|work)",
                Pattern.CASE_INSENSITIVE
        ).matcher(text);
        int max = 0;
        while (m.find()) {
            try {
                int val = Integer.parseInt(m.group(1));
                if (val > max && val < 60) max = val; // Sanity cap at 60
            } catch (NumberFormatException ignored) {}
        }
        return max;
    }

    /**
     * Dynamically extracts technology/skill keywords from resume text.
     * Uses a comprehensive pattern-based approach — NOT a hardcoded closed list.
     * Returns found skills merged with keyword scan results.
     */
    public List<String> extractDynamicSkills(String text) {
        if (text == null || text.isBlank()) return List.of();

        // ---- Section 1: Keyword scan from an extensive (but expandable) skill dictionary ----
        String[] knownSkills = {
            // Languages
            "Java", "Python", "JavaScript", "TypeScript", "C\\+\\+", "C#", "Go", "Golang", "Rust",
            "Kotlin", "Swift", "Scala", "PHP", "Ruby", "R", "MATLAB", "Dart", "Bash", "Shell",
            // Frontend
            "React", "React\\.js", "ReactJS", "Vue", "Vue\\.js", "Angular", "Svelte", "Next\\.js",
            "Nuxt", "HTML5", "CSS3", "SASS", "SCSS", "Tailwind CSS", "Bootstrap", "Material UI",
            "Redux", "Zustand", "Vite", "Webpack", "Babel", "jQuery",
            // Backend & Frameworks
            "Spring Boot", "Spring Security", "Spring Data JPA", "Spring Cloud", "Spring MVC",
            "Django", "FastAPI", "Flask", "Node\\.js", "Express", "NestJS", "ASP\\.NET",
            "Laravel", "Symfony", "Hibernate", "JPA", "Micronaut", "Quarkus",
            // Databases
            "MySQL", "PostgreSQL", "Oracle", "SQL Server", "SQLite", "MariaDB",
            "MongoDB", "Cassandra", "DynamoDB", "Redis", "Elasticsearch", "Neo4j",
            "HBase", "CouchDB", "Firebase", "Firestore", "InfluxDB", "TiDB",
            // Cloud & DevOps
            "AWS", "Azure", "GCP", "Google Cloud", "Cloudflare", "Heroku", "Vercel", "Netlify",
            "Docker", "Kubernetes", "Helm", "Terraform", "Ansible", "Pulumi",
            "CI/CD", "Jenkins", "GitHub Actions", "GitLab CI", "CircleCI", "ArgoCD",
            "Linux", "Ubuntu", "Nginx", "Apache", "Tomcat", "Kafka", "RabbitMQ",
            "S3", "EC2", "Lambda", "ECS", "EKS", "CloudWatch", "IAM", "VPC",
            // Architecture & Patterns
            "Microservices", "REST APIs", "GraphQL", "gRPC", "WebSockets", "Event-Driven",
            "CQRS", "DDD", "TDD", "BDD", "SOLID", "Design Patterns", "Clean Architecture",
            "Monorepo", "Service Mesh", "API Gateway", "Load Balancer",
            // AI/ML & Data
            "Machine Learning", "Deep Learning", "NLP", "TensorFlow", "PyTorch", "Keras",
            "Scikit-learn", "Pandas", "NumPy", "OpenCV", "Hugging Face", "LangChain",
            "Spark", "Hadoop", "Flink", "Airflow", "dbt", "Tableau", "Power BI",
            // Mobile
            "Android", "iOS", "React Native", "Flutter", "Ionic", "Xamarin",
            // Testing
            "JUnit", "Mockito", "Selenium", "Playwright", "Cypress", "Jest", "Pytest",
            "Postman", "Newman", "k6", "Gatling", "TestNG",
            // Tools & Collaboration
            "Git", "GitHub", "GitLab", "Bitbucket", "Jira", "Confluence", "Figma",
            "Agile", "Scrum", "Kanban", "SAFe", "Swagger", "OpenAPI",
            // Security
            "OAuth2", "JWT", "SAML", "OpenID Connect", "Spring Security", "Vault",
            "Penetration Testing", "OWASP"
        };

        java.util.Set<String> found = new java.util.LinkedHashSet<>();
        String lowerText = text.toLowerCase();

        for (String skill : knownSkills) {
            // Build a word-boundary aware pattern (handles C++, .NET, etc. gracefully)
            String regex = "(?i)\\b" + skill.replace(".", "\\.") + "\\b";
            if (Pattern.compile(regex).matcher(text).find()) {
                // Normalize the matched skill label
                String label = skill.replace("\\+\\+", "++").replace("\\.", ".");
                found.add(label);
            }
        }

        // ---- Section 2: Dynamic extraction — catch skills NOT in dictionary ----
        // Look for skill-section patterns: "Skills: X, Y, Z" or "• X • Y" or "Technologies: X, Y"
        Pattern sectionPattern = Pattern.compile(
            "(?:skills?|technologies|tools?|tech(?:nical)?\\s+stack|expertise|proficiencies?)\\s*[:\\-–]?\\s*([\\w\\s,|/+#.()&-]{5,300})",
            Pattern.CASE_INSENSITIVE
        );
        Matcher sectionMatcher = sectionPattern.matcher(text);
        while (sectionMatcher.find()) {
            String section = sectionMatcher.group(1);
            // Split by common delimiters
            String[] tokens = section.split("[,|•●◆\\n\\r\\t]+");
            for (String token : tokens) {
                String clean = token.trim().replaceAll("[^\\w\\s.#+/-]", "").trim();
                if (clean.length() >= 2 && clean.length() <= 40
                        && !clean.isBlank()
                        && !clean.toLowerCase().matches("(?:and|or|the|with|for|in|on|at|by|a|an)")) {
                    found.add(clean);
                }
            }
        }

        return List.copyOf(found);
    }
}
