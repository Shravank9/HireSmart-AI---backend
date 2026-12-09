package com.hiresmart.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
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
 * No Python, no external microservice.
 */
@Service
public class ResumeExtractionService {
    private static final long MAX_RESUME_SIZE = 15L * 1024 * 1024;
    private static final byte[] DOC_SIGNATURE = new byte[] {
            (byte) 0xd0, (byte) 0xcf, 0x11, (byte) 0xe0, (byte) 0xa1, (byte) 0xb1, 0x1a, (byte) 0xe1
    };

    // Supported MIME types
    private static final List<String> PDF_TYPES  = List.of("application/pdf");
    private static final List<String> DOCX_TYPES = List.of(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    private static final List<String> DOC_TYPES  = List.of("application/msword");

    // =========================================================
    // Public entry point
    // =========================================================

    /**
     * Extracts plain text from a PDF, DOCX, or DOC resume.
     *
     * @param file Spring MultipartFile received from the upload endpoint
     * @return Extracted plain-text content
     * @throws IOException if the byte[] cannot be read from the file
     */
    public String extractText(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String contentType = validateUpload(file, bytes);

        try {
            if (PDF_TYPES.contains(contentType)) {
                return extractFromPdf(bytes);
            } else if (DOCX_TYPES.contains(contentType)) {
                return extractFromDocx(bytes);
            } else if (DOC_TYPES.contains(contentType)) {
                return extractFromDoc(bytes);
            } else {
                throw new IOException("Unsupported resume format.");
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded resume could not be parsed.", e);
        }
    }

    public String validateUpload(MultipartFile file) throws IOException {
        if (file == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a resume file to upload.");
        }
        return validateUpload(file, file.getBytes());
    }

    private String validateUpload(MultipartFile file, byte[] bytes) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a non-empty resume file.");
        }
        if (file.getSize() > MAX_RESUME_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume files must be 15 MB or smaller.");
        }

        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The resume filename is required.");
        }
        String lowerFilename = filename.toLowerCase(java.util.Locale.ROOT);
        String expectedType;
        boolean validSignature;
        if (lowerFilename.endsWith(".pdf")) {
            expectedType = "application/pdf";
            validSignature = bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P'
                    && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
        } else if (lowerFilename.endsWith(".docx")) {
            expectedType = DOCX_TYPES.get(0);
            validSignature = bytes.length >= 4 && bytes[0] == 'P' && bytes[1] == 'K'
                    && bytes[2] == 0x03 && bytes[3] == 0x04;
        } else if (lowerFilename.endsWith(".doc")) {
            expectedType = DOC_TYPES.get(0);
            validSignature = startsWith(bytes, DOC_SIGNATURE);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, DOC, and DOCX resumes are supported.");
        }

        if (!validSignature) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file content does not match its filename.");
        }
        String declared = file.getContentType();
        if (declared != null && !declared.isBlank()
                && !"application/octet-stream".equalsIgnoreCase(declared)
                && !"binary/octet-stream".equalsIgnoreCase(declared)
                && !expectedType.equalsIgnoreCase(declared)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded resume content type is not supported.");
        }
        return expectedType;
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        if (content.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (content[i] != signature[i]) return false;
        }
        return true;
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
                throw new IOException("The PDF contains no extractable text.");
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
                throw new IOException("The DOCX contains no extractable text.");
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
                throw new IOException("The DOC contains no extractable text.");
            }
            return text;
        }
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
