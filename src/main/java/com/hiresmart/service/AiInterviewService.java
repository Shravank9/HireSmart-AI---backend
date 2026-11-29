package com.hiresmart.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiresmart.dto.AiDtos;
import com.hiresmart.entity.Job;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
public class AiInterviewService {

    @Value("${ai.gemini.api-key:}")
    private String geminiApiKey;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AiInterviewService() {
        this.objectMapper = new ObjectMapper();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    private String getEffectiveGeminiKey() {
        if (geminiApiKey != null && !geminiApiKey.trim().isEmpty()) {
            return geminiApiKey.trim();
        }
        String env = System.getenv("GEMINI_API_KEY");
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        return null;
    }

    /**
     * Generates structured interview questions for a job categorized by:
     * TECHNICAL, CODING, HR, and SCENARIO with difficulty ratings.
     * Uses Google Gemini AI with high-reliability fallback.
     */
    public List<AiDtos.QuestionItem> generateInterviewQuestions(Job job, String targetDifficulty) {
        String activeKey = getEffectiveGeminiKey();
        if (activeKey != null && !activeKey.trim().isEmpty()) {
            try {
                List<AiDtos.QuestionItem> aiQuestions = callGeminiForQuestions(job, targetDifficulty, activeKey);
                if (aiQuestions != null && !aiQuestions.isEmpty()) {
                    return aiQuestions;
                }
            } catch (Exception e) {
                System.err.println("⚠️ [Gemini Interview Questions Notice] " + e.getMessage() + ". Using fallback questions.");
            }
        }
        return getFallbackQuestions(job);
    }

    private List<AiDtos.QuestionItem> callGeminiForQuestions(Job job, String difficulty, String key) throws Exception {
        String skillsStr = job.getRequiredSkills() != null ? String.join(", ", job.getRequiredSkills()) : "General Engineering";
        String prompt = "You are a lead technical hiring manager. Generate exactly 4 realistic, high-quality interview questions for the following position:\n" +
                "Job Title: " + job.getTitle() + "\n" +
                "Required Skills: " + skillsStr + "\n" +
                "Difficulty: " + (difficulty != null ? difficulty : "MEDIUM") + "\n\n" +
                "Provide 1 TECHNICAL question, 1 CODING / SYSTEM ARCHITECTURE question, 1 SCENARIO problem-solving question, and 1 HR / BEHAVIORAL question.\n" +
                "Respond ONLY with a valid JSON array of objects conforming to this schema:\n" +
                "[{\"question\": \"...\", \"category\": \"TECHNICAL\", \"difficulty\": \"MEDIUM\", \"sampleAnswer\": \"...\"}]";

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + key.trim();
        Map<String, Object> contentMap = Map.of("parts", List.of(Map.of("text", prompt)));
        Map<String, Object> requestBodyMap = Map.of("contents", List.of(contentMap));
        String jsonPayload = objectMapper.writeValueAsString(requestBodyMap);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            String rawBody = response.body();
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            if (parts.isArray() && parts.size() > 0) {
                String replyText = parts.get(0).path("text").asText();
                int startIdx = replyText.indexOf("[");
                int endIdx = replyText.lastIndexOf("]");
                if (startIdx != -1 && endIdx != -1) {
                    String cleanJson = replyText.substring(startIdx, endIdx + 1);
                    JsonNode questionsArr = objectMapper.readTree(cleanJson);
                    if (questionsArr.isArray() && questionsArr.size() > 0) {
                        List<AiDtos.QuestionItem> list = new ArrayList<>();
                        for (JsonNode qNode : questionsArr) {
                            AiDtos.QuestionItem item = new AiDtos.QuestionItem(
                                    qNode.path("question").asText(),
                                    qNode.path("category").asText("TECHNICAL"),
                                    qNode.path("difficulty").asText(difficulty != null ? difficulty : "MEDIUM"),
                                    qNode.path("sampleAnswer").asText()
                            );
                            list.add(item);
                        }
                        return list;
                    }
                }
            }
        }
        return null;
    }

    private List<AiDtos.QuestionItem> getFallbackQuestions(Job job) {
        List<AiDtos.QuestionItem> questions = new ArrayList<>();
        String title = job.getTitle() != null ? job.getTitle() : "";

        if (title.toLowerCase().contains("java") || title.toLowerCase().contains("spring")) {
            questions.add(new AiDtos.QuestionItem(
                    "Explain the Spring Boot application lifecycle and how auto-configuration works via @EnableAutoConfiguration.",
                    "TECHNICAL", "MEDIUM",
                    "Auto-configuration uses META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports and @ConditionalOnClass annotations."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "How do you implement a stateless JWT authentication filter in Spring Security 6 without deprecated WebSecurityConfigurerAdapter?",
                    "CODING", "HARD",
                    "Extend OncePerRequestFilter, register it before UsernamePasswordAuthenticationFilter, and configure SecurityFilterChain bean with sessionCreationPolicy(SessionCreationPolicy.STATELESS)."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "Describe how you would design a resume upload microservice that stores PDFs in Cloudflare R2 and indexes extracted text in MySQL without blocking web worker threads.",
                    "SCENARIO", "HARD",
                    "Offload heavy PDFBox extraction and R2 streaming to an @Async thread pool or message queue, writing initial metadata to MySQL first."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "Tell me about a situation where a production service was experiencing high latency or memory leaks, and how you diagnosed it.",
                    "HR", "EASY",
                    "Use tools like JConsole, VisualVM, heap dump analysis, or Prometheus metrics to identify garbage collection pauses or thread deadlocks."
            ));
        } else if (title.toLowerCase().contains("ai") || title.toLowerCase().contains("ml") || title.toLowerCase().contains("python")) {
            questions.add(new AiDtos.QuestionItem(
                    "What is Retrieval-Augmented Generation (RAG), and how do you prevent hallucinations when querying vector embeddings?",
                    "TECHNICAL", "MEDIUM",
                    "RAG retrieves relevant chunks via vector similarity search, feeds them as context into the LLM system prompt, and applies citation verification."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "Write a Python function to compute cosine similarity between two vector embeddings without using NumPy.",
                    "CODING", "EASY",
                    "Calculate dot product divided by the product of Euclidean norms (magnitude of each vector)."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "How do you evaluate and benchmark the accuracy of an automated resume parsing model in production?",
                    "SCENARIO", "MEDIUM",
                    "Establish a ground-truth test set of 200 diverse resumes, measure precision, recall, and F1-score across entity extraction fields."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "Describe how you resolve technical debt in machine learning data pipelines when models need regular retraining.",
                    "HR", "EASY",
                    "Implement feature stores, schema validation gates, and automated data lineage tracking."
            ));
        } else {
            questions.add(new AiDtos.QuestionItem(
                    "Explain the difference between optimistic locking and pessimistic locking in relational database transactions.",
                    "TECHNICAL", "MEDIUM",
                    "Optimistic locking uses a version column and detects conflicts at commit time. Pessimistic locking acquires row locks via SELECT FOR UPDATE."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "How do you optimize React component re-renders when managing complex state across multiple dashboard widgets?",
                    "TECHNICAL", "MEDIUM",
                    "Use React.memo, useMemo, useCallback, and keep state localized or leverage zustand/context with fine-grained selectors."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "How do you handle disagreement with a tech lead or product manager regarding architecture trade-offs under tight deadlines?",
                    "HR", "EASY",
                    "Focus on data and user requirements, document architectural decision records (ADRs), and balance rapid MVP delivery with tech debt tracking."
            ));
            questions.add(new AiDtos.QuestionItem(
                    "Describe how you design REST APIs to maintain backward compatibility across multiple mobile and web client releases.",
                    "SCENARIO", "MEDIUM",
                    "Utilize URL versioning or header content negotiation, deprecate fields gracefully without removal, and maintain additive schema changes."
            ));
        }
        return questions;
    }

    /**
     * Evaluates a candidate's mock interview responses and generates a comprehensive evaluation report.
     * Powered by Google Gemini AI with intelligent fallback.
     */
    public AiDtos.InterviewEvaluationDto evaluateInterviewResponses(String candidateAnswersTranscript) {
        String activeKey = getEffectiveGeminiKey();
        if (activeKey != null && !activeKey.trim().isEmpty() && candidateAnswersTranscript != null && !candidateAnswersTranscript.isBlank()) {
            try {
                AiDtos.InterviewEvaluationDto aiEval = callGeminiForEvaluation(candidateAnswersTranscript, activeKey);
                if (aiEval != null) {
                    return aiEval;
                }
            } catch (Exception e) {
                System.err.println("⚠️ [Gemini Interview Evaluation Notice] " + e.getMessage() + ". Using fallback scoring.");
            }
        }

        return getFallbackEvaluation(candidateAnswersTranscript);
    }

    private AiDtos.InterviewEvaluationDto callGeminiForEvaluation(String transcript, String key) throws Exception {
        String prompt = "You are an expert AI technical recruiter and engineering hiring director.\n" +
                "Evaluate this candidate's interview responses below:\n" +
                "\"\"\"\n" + transcript + "\n\"\"\"\n\n" +
                "CRITICAL SCORING RULES:\n" +
                "1. Strictly analyze what the candidate ACTUALLY answered.\n" +
                "2. If the candidate SKIPPED questions, said 'skip', gave trivial responses ('idk', 'pass', 'no answer'), or left questions blank / 'No response recorded' / '(Candidate skipped this question without answering)', you MUST assign a failing score between 0.0 and 10.0 for those questions.\n" +
                "3. If ALL or MOST questions were skipped or unanswered, overallScore, technicalScore, clarityScore, and relevanceScore MUST be strictly between 5.0 and 10.0. NEVER award passing scores (50%+) to a candidate who skipped questions!\n" +
                "4. In 'strengths', if questions were skipped, do NOT hallucinate technical depth or architecture. State truthfully: 'Candidate participated in the session but did not submit technical answers.'\n" +
                "5. In 'areasForImprovement', state explicitly: 'Candidate skipped the technical questions. Must provide detailed verbal or typed architectural solutions.'\n" +
                "6. Only award high scores (70-95%) if the candidate actually articulated real technical concepts, frameworks, trade-offs, and metrics.\n\n" +
                "Respond ONLY with a valid JSON object matching this schema:\n" +
                "{\n" +
                "  \"technicalScore\": 10.0,\n" +
                "  \"clarityScore\": 10.0,\n" +
                "  \"relevanceScore\": 10.0,\n" +
                "  \"overallScore\": 10.0,\n" +
                "  \"strengths\": [\"...\"],\n" +
                "  \"areasForImprovement\": [\"...\"],\n" +
                "  \"summary\": \"...\"\n" +
                "}";

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + key.trim();
        Map<String, Object> contentMap = Map.of("parts", List.of(Map.of("text", prompt)));
        Map<String, Object> requestBodyMap = Map.of("contents", List.of(contentMap));
        String jsonPayload = objectMapper.writeValueAsString(requestBodyMap);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            String rawBody = response.body();
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            if (parts.isArray() && parts.size() > 0) {
                String replyText = parts.get(0).path("text").asText();
                int startIdx = replyText.indexOf("{");
                int endIdx = replyText.lastIndexOf("}");
                if (startIdx != -1 && endIdx != -1) {
                    String cleanJson = replyText.substring(startIdx, endIdx + 1);
                    JsonNode node = objectMapper.readTree(cleanJson);

                    AiDtos.InterviewEvaluationDto dto = new AiDtos.InterviewEvaluationDto();
                    dto.setTechnicalScore(BigDecimal.valueOf(node.path("technicalScore").asDouble(20.0)).setScale(1, RoundingMode.HALF_UP));
                    dto.setClarityScore(BigDecimal.valueOf(node.path("clarityScore").asDouble(20.0)).setScale(1, RoundingMode.HALF_UP));
                    dto.setRelevanceScore(BigDecimal.valueOf(node.path("relevanceScore").asDouble(20.0)).setScale(1, RoundingMode.HALF_UP));
                    dto.setOverallScore(BigDecimal.valueOf(node.path("overallScore").asDouble(20.0)).setScale(2, RoundingMode.HALF_UP));

                    List<String> strengths = new ArrayList<>();
                    node.path("strengths").forEach(s -> strengths.add(s.asText()));
                    dto.setStrengths(strengths.isEmpty() ? List.of("Session initialized") : strengths);

                    List<String> improvements = new ArrayList<>();
                    node.path("areasForImprovement").forEach(i -> improvements.add(i.asText()));
                    dto.setAreasForImprovement(improvements.isEmpty() ? List.of("Provide technical answers") : improvements);

                    dto.setSummary(node.path("summary").asText("Evaluation completed."));
                    return dto;
                }
            }
        }
        return null;
    }

    private AiDtos.InterviewEvaluationDto getFallbackEvaluation(String candidateAnswersTranscript) {
        AiDtos.InterviewEvaluationDto evaluation = new AiDtos.InterviewEvaluationDto();
        
        // Count meaningful technical words
        String clean = candidateAnswersTranscript != null ? candidateAnswersTranscript.toLowerCase() : "";
        String answersOnly = clean.replaceAll("question\\s+\\d+:.*?(?=answer:|$)", "")
                                  .replace("answer:", "")
                                  .replace("no response recorded", "")
                                  .replace("skipped", "")
                                  .replace("skip", "")
                                  .trim();
        int meaningfulWords = answersOnly.isEmpty() ? 0 : answersOnly.split("\\s+").length;

        if (meaningfulWords < 12) {
            // The candidate skipped or gave essentially no answer
            evaluation.setTechnicalScore(BigDecimal.valueOf(10.0));
            evaluation.setClarityScore(BigDecimal.valueOf(15.0));
            evaluation.setRelevanceScore(BigDecimal.valueOf(10.0));
            evaluation.setOverallScore(BigDecimal.valueOf(11.67));

            evaluation.setStrengths(List.of(
                "Successfully joined the AI mock interview session"
            ));

            evaluation.setAreasForImprovement(List.of(
                "All or most technical questions were skipped or left unanswered",
                "Must provide verbal or written explanations to receive a passing technical score",
                "Explain architecture patterns, trade-offs, and concrete technical solutions"
            ));

            evaluation.setSummary("Session Incomplete (12%): The candidate skipped the interview questions without providing technical explanations. To receive an accurate passing score, please answer each technical question verbally or in writing.");

            return evaluation;
        }

        double techScore = Math.min(92.0, 45.0 + (meaningfulWords * 0.4));
        double clarityScore = Math.min(90.0, 50.0 + (meaningfulWords * 0.35));
        double relevanceScore = Math.min(92.0, 50.0 + (meaningfulWords * 0.35));
        double overallScore = (techScore * 0.4) + (clarityScore * 0.3) + (relevanceScore * 0.3);

        evaluation.setTechnicalScore(BigDecimal.valueOf(techScore).setScale(1, RoundingMode.HALF_UP));
        evaluation.setClarityScore(BigDecimal.valueOf(clarityScore).setScale(1, RoundingMode.HALF_UP));
        evaluation.setRelevanceScore(BigDecimal.valueOf(relevanceScore).setScale(1, RoundingMode.HALF_UP));
        evaluation.setOverallScore(BigDecimal.valueOf(overallScore).setScale(2, RoundingMode.HALF_UP));

        evaluation.setStrengths(Arrays.asList(
                "Attempted verbal responses with technical terminology",
                "Addressed core concepts of the technical prompts"
        ));

        evaluation.setAreasForImprovement(Arrays.asList(
                "Expand on edge-case error recovery scenarios and production concurrency",
                "Include concrete quantitative performance metrics and trade-offs"
        ));

        evaluation.setSummary("Candidate attempted the interview questions (" + meaningfulWords + " words). Review the areas for improvement to strengthen technical depth for final recruiter rounds.");

        return evaluation;
    }
}
