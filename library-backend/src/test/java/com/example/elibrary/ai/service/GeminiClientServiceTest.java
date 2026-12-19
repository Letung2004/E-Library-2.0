package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.common.exception.AiServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiClientServiceTest {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String TEST_API_KEY = "test-gemini-api-key-not-real";

    private GeminiProperties properties;
    private MockRestServiceServer mockServer;
    private GeminiClientService geminiClientService;

    @BeforeEach
    void setUp() {
        properties = new GeminiProperties();
        properties.getGemini().setApiKey(TEST_API_KEY);
        properties.getGemini().setBaseUrl(BASE_URL);
        properties.getGemini().setChatModel("gemini-flash-lite-latest");
        properties.getGemini().setEmbeddingModel("gemini-embedding-001");
        properties.getGemini().setEmbeddingDimensions(768);
        properties.getRag().setEmbedBatchSize(2);

        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        mockServer = MockRestServiceServer.bindTo(builder).build();
        geminiClientService = new GeminiClientService(properties, builder.build());
    }

    @Test
    @DisplayName("Khi chưa cấu hình GEMINI_API_KEY, các hàm gọi AI ném ngay AiServiceException 503 mà không gọi HTTP")
    void missingApiKey_ThrowsServiceUnavailable503Immediately() {
        properties.getGemini().setApiKey("   ");

        assertFalse(geminiClientService.isConfigured());

        AiServiceException ex1 = assertThrows(AiServiceException.class,
                () -> geminiClientService.embedQuery("Câu hỏi kiểm thử?"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex1.getStatus());

        AiServiceException ex2 = assertThrows(AiServiceException.class,
                () -> geminiClientService.embedDocumentsBatch(List.of("Đoạn 1")));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex2.getStatus());

        AiServiceException ex3 = assertThrows(AiServiceException.class,
                () -> geminiClientService.generateAnswer("System", "Prompt"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex3.getStatus());

        mockServer.verify();
    }

    @Test
    @DisplayName("Chuẩn hóa URL và tên model giữ nguyên /v1beta, loại bỏ dấu / dư hoặc tiền tố models/ bị lặp")
    void urlAndModelNormalization_PreservesV1BetaAndPreventsDuplicateModelsPrefix() {
        properties.getGemini().setBaseUrl("\"https://generativelanguage.googleapis.com/v1beta///\"");
        properties.getGemini().setChatModel("\"/models/models/gemini-flash-lite-latest\"");

        assertEquals("gemini-flash-lite-latest", geminiClientService.getChatModelName());
        assertEquals(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-lite-latest:generateContent",
                geminiClientService.buildEndpointUri("/models/" + geminiClientService.getChatModelName() + ":generateContent").toString());

        String sanitized = geminiClientService.sanitizeForLog("Error with key=" + TEST_API_KEY);
        assertFalse(sanitized.contains(TEST_API_KEY));
        assertTrue(sanitized.contains("***REDACTED***"));
    }

    @Test
    @DisplayName("embedQuery gửi API key qua header x-goog-api-key (không gắn vào URL) với taskType RETRIEVAL_QUERY")
    void embedQuery_ValidResponse_SendsKeyHeaderAndParsesVector() {
        mockServer.expect(requestTo(BASE_URL + "/models/gemini-embedding-001:embedContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andExpect(content().string(containsString("\"taskType\":\"RETRIEVAL_QUERY\"")))
                .andExpect(content().string(containsString("\"outputDimensionality\":768")))
                .andRespond(withSuccess(
                        "{\"embedding\":{\"values\":[0.25,-0.5,0.75]}}",
                        MediaType.APPLICATION_JSON));

        assertTrue(geminiClientService.isConfigured());
        double[] vector = geminiClientService.embedQuery("Kiến trúc Spring Boot là gì?");

        assertArrayEquals(new double[]{0.25, -0.5, 0.75}, vector, 1e-9);
        mockServer.verify();
    }

    @Test
    @DisplayName("embedDocumentsBatch tự động chia lô theo embedBatchSize và gọi :batchEmbedContents với RETRIEVAL_DOCUMENT")
    void embedDocumentsBatch_SplitsIntoBatchesAndReturnsAllVectorsInOrder() {
        mockServer.expect(requestTo(BASE_URL + "/models/gemini-embedding-001:batchEmbedContents"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andExpect(content().string(containsString("\"taskType\":\"RETRIEVAL_DOCUMENT\"")))
                .andRespond(withSuccess(
                        "{\"embeddings\":[{\"values\":[0.1,0.2]},{\"values\":[0.3,0.4]}]}",
                        MediaType.APPLICATION_JSON));

        mockServer.expect(requestTo(BASE_URL + "/models/gemini-embedding-001:batchEmbedContents"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andRespond(withSuccess(
                        "{\"embeddings\":[{\"values\":[0.5,0.6]}]}",
                        MediaType.APPLICATION_JSON));

        List<double[]> vectors = geminiClientService.embedDocumentsBatch(
                List.of("Đoạn văn 1", "Đoạn văn 2", "Đoạn văn 3"));

        assertEquals(3, vectors.size());
        assertArrayEquals(new double[]{0.1, 0.2}, vectors.get(0), 1e-9);
        assertArrayEquals(new double[]{0.3, 0.4}, vectors.get(1), 1e-9);
        assertArrayEquals(new double[]{0.5, 0.6}, vectors.get(2), 1e-9);
        mockServer.verify();
    }

    @Test
    @DisplayName("generateAnswer parse thành công JSON kể cả khi Content-Type trả về application/octet-stream và bỏ qua phần thought")
    void generateAnswer_HandlesOctetStreamContentTypeAndSkipsThoughtParts() {
        String geminiJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "role": "model",
                        "parts": [
                          { "text": "Suy nghĩ nội bộ...", "thought": true },
                          { "text": "Tài liệu trình bày kiến trúc phân lớp rõ ràng [Trang 2]." }
                        ]
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """;

        mockServer.expect(requestTo(BASE_URL + "/models/gemini-flash-lite-latest:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", TEST_API_KEY))
                .andExpect(content().string(containsString("\"temperature\":0.2")))
                .andRespond(withSuccess(
                        geminiJson.getBytes(StandardCharsets.UTF_8),
                        MediaType.APPLICATION_OCTET_STREAM));

        String answer = geminiClientService.generateAnswer(
                "Chỉ trả lời theo ngữ cảnh.",
                "Kiến trúc của hệ thống được mô tả thế nào?");

        assertEquals("Tài liệu trình bày kiến trúc phân lớp rõ ràng [Trang 2].", answer);
        mockServer.verify();
    }

    @Test
    @DisplayName("Ánh xạ chuẩn mã lỗi HTTP từ Gemini: 401/429 sang 503; 404 và 500 sang 502 kèm thông báo rõ")
    void httpErrors_AreMappedToExpectedAiServiceExceptionStatuses() {
        // 1. HTTP 401 -> 503
        mockServer.expect(requestTo(BASE_URL + "/models/gemini-embedding-001:embedContent"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        AiServiceException authEx = assertThrows(AiServiceException.class,
                () -> geminiClientService.embedQuery("Test 401"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, authEx.getStatus());
        mockServer.verify();

        // 2. HTTP 429 -> 503
        mockServer.reset();
        mockServer.expect(requestTo(BASE_URL + "/models/gemini-flash-lite-latest:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        AiServiceException rateLimitEx = assertThrows(AiServiceException.class,
                () -> geminiClientService.generateAnswer("System", "Test 429"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, rateLimitEx.getStatus());
        mockServer.verify();

        // 3. HTTP 404 -> 502 kèm hướng dẫn kiểm tra GEMINI_CHAT_MODEL
        mockServer.reset();
        mockServer.expect(requestTo(BASE_URL + "/models/gemini-flash-lite-latest:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":404,\"message\":\"Model is not found\"}}"));

        AiServiceException notFoundEx = assertThrows(AiServiceException.class,
                () -> geminiClientService.generateAnswer("System", "Test 404"));
        assertEquals(HttpStatus.BAD_GATEWAY, notFoundEx.getStatus());
        assertTrue(notFoundEx.getMessage().contains("HTTP 404"));
        mockServer.verify();

        // 4. HTTP 500 -> 502
        mockServer.reset();
        mockServer.expect(requestTo(BASE_URL + "/models/gemini-flash-lite-latest:generateContent"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        AiServiceException upstreamEx = assertThrows(AiServiceException.class,
                () -> geminiClientService.generateAnswer("System", "Test 500"));
        assertEquals(HttpStatus.BAD_GATEWAY, upstreamEx.getStatus());
        mockServer.verify();
    }
}
