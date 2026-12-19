package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.common.exception.AiServiceException;
import com.example.elibrary.common.exception.BadRequestException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Service
@Slf4j
public class GeminiClientService {

    static final String API_KEY_HEADER = "x-goog-api-key";
    private static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String DEFAULT_CHAT_MODEL = "gemini-flash-lite-latest";
    private static final String DEFAULT_EMBEDDING_MODEL = "gemini-embedding-001";
    private static final int GEMINI_MAX_BATCH_SIZE = 100;
    private static final double RAG_GENERATION_TEMPERATURE = 0.2;
    private static final int MAX_LOG_BODY_CHARS = 1000;

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final GeminiProperties properties;
    private final RestClient geminiRestClient;

    public GeminiClientService(GeminiProperties properties,
                               @Qualifier("geminiRestClient") RestClient geminiRestClient) {
        this.properties = properties;
        this.geminiRestClient = geminiRestClient;
    }

    public boolean isConfigured() {
        return properties != null
                && properties.getGemini() != null
                && StringUtils.hasText(stripQuotesAndTrim(properties.getGemini().getApiKey()));
    }

    public void requireApiKey() {
        if (!isConfigured()) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Tính năng AI chưa được cấu hình (thiếu GEMINI_API_KEY). Vui lòng liên hệ Quản trị viên.");
        }
    }

    public String getChatModelName() {
        String configured = properties.getGemini() != null ? properties.getGemini().getChatModel() : null;
        return normalizeModelName(configured, DEFAULT_CHAT_MODEL);
    }

    public String getEmbeddingModelName() {
        String configured = properties.getGemini() != null ? properties.getGemini().getEmbeddingModel() : null;
        return normalizeModelName(configured, DEFAULT_EMBEDDING_MODEL);
    }

    public double[] embedQuery(String queryText) {
        requireApiKey();
        if (!StringUtils.hasText(queryText)) {
            throw new BadRequestException("Câu hỏi không được để trống");
        }

        String modelName = getEmbeddingModelName();
        String fullModelId = "models/" + modelName;
        Integer dimensions = resolveOutputDimensionality();
        URI endpointUri = buildEndpointUri("/models/" + modelName + ":embedContent");

        EmbedContentRequest payload = new EmbedContentRequest(
                fullModelId,
                Content.ofText(null, queryText.trim()),
                "RETRIEVAL_QUERY",
                dimensions);

        EmbedContentResponse response = postJsonAndParse(endpointUri, payload, EmbedContentResponse.class);

        if (response == null
                || response.embedding() == null
                || response.embedding().values() == null
                || response.embedding().values().length == 0) {
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Phản hồi vector embedding từ dịch vụ Gemini AI không hợp lệ.");
        }

        return response.embedding().values();
    }

    public List<double[]> embedDocumentsBatch(List<String> texts) {
        requireApiKey();
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }

        String modelName = getEmbeddingModelName();
        String fullModelId = "models/" + modelName;
        Integer dimensions = resolveOutputDimensionality();
        URI endpointUri = buildEndpointUri("/models/" + modelName + ":batchEmbedContents");

        int configuredBatch = (properties.getRag() != null && properties.getRag().getEmbedBatchSize() > 0)
                ? properties.getRag().getEmbedBatchSize()
                : 50;
        int batchSize = Math.min(GEMINI_MAX_BATCH_SIZE, Math.max(1, configuredBatch));

        List<double[]> allEmbeddings = new ArrayList<>(texts.size());

        for (int start = 0; start < texts.size(); start += batchSize) {
            int end = Math.min(start + batchSize, texts.size());
            List<String> subBatch = texts.subList(start, end);

            List<EmbedContentRequest> itemRequests = subBatch.stream()
                    .map(text -> new EmbedContentRequest(
                            fullModelId,
                            Content.ofText(null, text),
                            "RETRIEVAL_DOCUMENT",
                            dimensions))
                    .toList();

            BatchEmbedContentsRequest batchPayload = new BatchEmbedContentsRequest(itemRequests);

            BatchEmbedContentsResponse response = postJsonAndParse(
                    endpointUri, batchPayload, BatchEmbedContentsResponse.class);

            if (response == null
                    || response.embeddings() == null
                    || response.embeddings().size() != subBatch.size()) {
                throw new AiServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "Phản hồi batch embedding từ dịch vụ Gemini AI không khớp số lượng đoạn văn bản.");
            }

            for (ContentEmbedding item : response.embeddings()) {
                if (item == null || item.values() == null || item.values().length == 0) {
                    throw new AiServiceException(
                            HttpStatus.BAD_GATEWAY,
                            "Dịch vụ Gemini AI trả về vector embedding rỗng cho đoạn tài liệu.");
                }
                allEmbeddings.add(item.values());
            }
        }

        log.debug("Generated {} document chunk embeddings using model {}", allEmbeddings.size(), modelName);
        return allEmbeddings;
    }

    public String generateAnswer(String systemInstruction, String userPrompt) {
        requireApiKey();
        if (!StringUtils.hasText(userPrompt)) {
            throw new BadRequestException("Nội dung truy vấn AI không được để trống");
        }

        String modelName = getChatModelName();
        URI endpointUri = buildEndpointUri("/models/" + modelName + ":generateContent");

        Content sysContent = StringUtils.hasText(systemInstruction)
                ? Content.ofText(null, systemInstruction.trim())
                : null;

        GenerateContentRequest payload = new GenerateContentRequest(
                sysContent,
                List.of(Content.ofText("user", userPrompt.trim())),
                new GenerationConfig(RAG_GENERATION_TEMPERATURE));

        GenerateContentResponse response = postJsonAndParse(
                endpointUri, payload, GenerateContentResponse.class);

        if (response == null) {
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Không nhận được phản hồi từ dịch vụ Gemini AI.");
        }

        if (response.promptFeedback() != null && StringUtils.hasText(response.promptFeedback().blockReason())) {
            log.warn("Gemini blocked prompt on [POST {}] with reason: {}",
                    endpointUri, response.promptFeedback().blockReason());
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Câu hỏi không thể xử lý do bộ lọc an toàn nội dung của dịch vụ AI.");
        }

        String extractedText = extractCandidateText(response);
        if (!StringUtils.hasText(extractedText)) {
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Dịch vụ Gemini AI không trả về nội dung câu trả lời hợp lệ.");
        }

        return extractedText.trim();
    }

    URI buildEndpointUri(String relativeEndpointPath) {
        String rawBase = (properties != null && properties.getGemini() != null)
                ? stripQuotesAndTrim(properties.getGemini().getBaseUrl())
                : null;
        String base = StringUtils.hasText(rawBase) ? rawBase : DEFAULT_BASE_URL;
        String normalizedBase = base.replaceAll("/+$", "");

        String normalizedPath = relativeEndpointPath.startsWith("/")
                ? relativeEndpointPath
                : "/" + relativeEndpointPath;

        return URI.create(normalizedBase + normalizedPath);
    }

    private <T> T postJsonAndParse(URI endpointUri, Object requestPayload, Class<T> responseType) {
        byte[] rawBytes = executeGeminiCall("POST", endpointUri, () ->
                geminiRestClient.post()
                        .uri(endpointUri)
                        .header(API_KEY_HEADER, getTrimmedApiKey())
                        .body(requestPayload)
                        .retrieve()
                        .body(byte[].class));

        if (rawBytes == null || rawBytes.length == 0) {
            log.error("Gemini API returned empty body [POST {}]", endpointUri);
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Dịch vụ Gemini AI trả về phản hồi rỗng (có thể do ngắt kết nối hoặc hết thời gian chờ).");
        }

        String rawBody = new String(rawBytes, StandardCharsets.UTF_8);
        if (!StringUtils.hasText(rawBody)) {
            log.error("Gemini API returned blank body [POST {}]", endpointUri);
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Dịch vụ Gemini AI trả về phản hồi rỗng.");
        }

        try {
            return JSON_MAPPER.readValue(rawBody, responseType);
        } catch (JsonProcessingException ex) {
            log.error("Failed to parse Gemini JSON response [POST {}] rawBody={}",
                    endpointUri, sanitizeForLog(rawBody), ex);
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Phản hồi từ dịch vụ Gemini AI không đúng định dạng JSON.",
                    ex);
        }
    }

    private <T> T executeGeminiCall(String httpMethod, URI endpointUri, Supplier<T> call) {
        String safeEndpoint = endpointUri.toString();
        long startNanos = System.nanoTime();
        try {
            log.debug("Calling Gemini API: {} {}", httpMethod, safeEndpoint);
            T result = call.get();
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
            log.debug("Gemini API succeeded [{} {}] in {} ms", httpMethod, safeEndpoint, elapsedMs);
            return result;
        } catch (HttpClientErrorException ex) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
            int statusCode = ex.getStatusCode().value();
            String safeBody = sanitizeForLog(ex.getResponseBodyAsString());
            log.warn("Gemini API client error [{} {} -> HTTP {} after {} ms] responseBody={}",
                    httpMethod, safeEndpoint, statusCode, elapsedMs, safeBody);

            if (statusCode == 401 || statusCode == 403) {
                throw new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "GEMINI_API_KEY không hợp lệ hoặc không có quyền truy cập mô hình Gemini.",
                        ex);
            }
            if (statusCode == 429) {
                throw new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Dịch vụ AI tạm thời quá tải hoặc vượt hạn mức sử dụng. Vui lòng thử lại sau ít phút.",
                        ex);
            }
            if (statusCode == 404) {
                throw new AiServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "Không tìm thấy mô hình hoặc endpoint Gemini AI (" + endpointUri.getPath()
                                + " - HTTP 404). Vui lòng kiểm tra GEMINI_CHAT_MODEL / GEMINI_EMBEDDING_MODEL trong .env.",
                        ex);
            }
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Yêu cầu tới dịch vụ Gemini AI không thành công (HTTP " + statusCode + ").",
                    ex);
        } catch (HttpServerErrorException ex) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
            int statusCode = ex.getStatusCode().value();
            String safeBody = sanitizeForLog(ex.getResponseBodyAsString());
            log.error("Gemini API upstream server error [{} {} -> HTTP {} after {} ms] responseBody={}",
                    httpMethod, safeEndpoint, statusCode, elapsedMs, safeBody);
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Dịch vụ Gemini AI đang gặp sự cố tạm thời. Vui lòng thử lại sau.",
                    ex);
        } catch (ResourceAccessException ex) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
            log.error("Network/timeout error communicating with Gemini API [{} {} after {} ms]: {}",
                    httpMethod, safeEndpoint, elapsedMs, sanitizeForLog(ex.getMessage()));
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể kết nối hoặc quá thời gian chờ phản hồi từ dịch vụ Gemini AI (" + elapsedMs + " ms).",
                    ex);
        } catch (RestClientException ex) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
            log.error("Unexpected RestClient error calling Gemini API [{} {} after {} ms]: {}",
                    httpMethod, safeEndpoint, elapsedMs, sanitizeForLog(ex.getMessage()));
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Đã xảy ra lỗi giao tiếp với dịch vụ Gemini AI.",
                    ex);
        }
    }

    String sanitizeForLog(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "<empty>";
        }
        String sanitized = raw;
        if (isConfigured()) {
            String secret = getTrimmedApiKey();
            if (!secret.isEmpty()) {
                sanitized = sanitized.replace(secret, "***REDACTED***");
            }
        }
        sanitized = sanitized.replaceAll("\\s+", " ").trim();
        if (sanitized.length() > MAX_LOG_BODY_CHARS) {
            return sanitized.substring(0, MAX_LOG_BODY_CHARS) + "...(truncated)";
        }
        return sanitized;
    }

    private String extractCandidateText(GenerateContentResponse response) {
        if (response.candidates() == null || response.candidates().isEmpty()) {
            return "";
        }

        Candidate firstCandidate = response.candidates().get(0);
        if (firstCandidate == null
                || firstCandidate.content() == null
                || firstCandidate.content().parts() == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (Part part : firstCandidate.content().parts()) {
            if (part == null || Boolean.TRUE.equals(part.thought()) || part.text() == null) {
                continue;
            }
            sb.append(part.text());
        }
        return sb.toString();
    }

    private Integer resolveOutputDimensionality() {
        int dims = properties.getGemini() != null ? properties.getGemini().getEmbeddingDimensions() : 0;
        return dims > 0 ? dims : null;
    }

    private String getTrimmedApiKey() {
        return stripQuotesAndTrim(properties.getGemini().getApiKey());
    }

    static String normalizeModelName(String rawModel, String fallback) {
        String candidate = stripQuotesAndTrim(rawModel);
        if (!StringUtils.hasText(candidate)) {
            candidate = fallback;
        }
        while (candidate.startsWith("/")) {
            candidate = candidate.substring(1).trim();
        }
        while (candidate.startsWith("models/")) {
            candidate = candidate.substring("models/".length()).trim();
        }
        return StringUtils.hasText(candidate) ? candidate : fallback;
    }

    private static String stripQuotesAndTrim(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() >= 2
                && ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'")))) {
            return trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    // =========================================================================
    // Internal Wire Records for Gemini Developer API (v1beta)
    // =========================================================================

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(String text, Boolean thought) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(String role, List<Part> parts) {
        static Content ofText(String role, String text) {
            return new Content(role, List.of(new Part(text, null)));
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record EmbedContentRequest(
            String model,
            Content content,
            String taskType,
            Integer outputDimensionality) {
    }

    record BatchEmbedContentsRequest(List<EmbedContentRequest> requests) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ContentEmbedding(double[] values) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EmbedContentResponse(ContentEmbedding embedding) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record BatchEmbedContentsResponse(List<ContentEmbedding> embeddings) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GenerationConfig(Double temperature) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GenerateContentRequest(
            Content systemInstruction,
            List<Content> contents,
            GenerationConfig generationConfig) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PromptFeedback(String blockReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GenerateContentResponse(List<Candidate> candidates, PromptFeedback promptFeedback) {
    }
}
