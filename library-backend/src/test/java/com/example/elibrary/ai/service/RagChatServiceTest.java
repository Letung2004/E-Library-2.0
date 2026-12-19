package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.ai.dto.ChatRequest;
import com.example.elibrary.ai.dto.ChatResponse;
import com.example.elibrary.ai.dto.DocumentChunk;
import com.example.elibrary.ai.dto.DocumentVectorIndex;
import com.example.elibrary.ai.dto.IngestResponse;
import com.example.elibrary.common.exception.AiServiceException;
import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.common.storage.FileStorageService;
import com.example.elibrary.document.model.Document;
import com.example.elibrary.document.service.DocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RagChatServiceTest {

    @Mock
    private DocumentService documentService;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private PdfTextExtractorService pdfTextExtractorService;

    @Mock
    private TextChunkerService textChunkerService;

    @Mock
    private GeminiClientService geminiClientService;

    @Mock
    private VectorStoreService vectorStoreService;

    private GeminiProperties properties;
    private RagChatService ragChatService;

    @BeforeEach
    void setUp() {
        properties = new GeminiProperties();
        ragChatService = new RagChatService(
                documentService,
                fileStorageService,
                pdfTextExtractorService,
                textChunkerService,
                geminiClientService,
                vectorStoreService,
                properties);
    }

    @Test
    @DisplayName("ingestDocument khi chưa cấu hình GEMINI_API_KEY ném AiServiceException 503 trước khi đọc file")
    void ingestDocument_MissingApiKey_ThrowsAiServiceException503() {
        doThrow(new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "Thiếu GEMINI_API_KEY"))
                .when(geminiClientService).requireApiKey();

        AiServiceException ex = assertThrows(AiServiceException.class,
                () -> ragChatService.ingestDocument(1));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        verify(documentService, never()).findById(any());
        verify(fileStorageService, never()).loadFileAsResource(any());
    }

    @Test
    @DisplayName("ingestDocument với tài liệu không phải định dạng PDF ném BadRequestException")
    void ingestDocument_NonPdfFile_ThrowsBadRequestException() {
        Document wordDoc = Document.builder()
                .documentId(12)
                .title("Báo cáo tổng kết")
                .filePath("uuid_report.docx")
                .build();

        when(documentService.findById(12)).thenReturn(wordDoc);

        assertThrows(BadRequestException.class, () -> ragChatService.ingestDocument(12));

        verify(fileStorageService, never()).loadFileAsResource(any());
        verify(geminiClientService, never()).embedDocumentsBatch(any());
        verify(vectorStoreService, never()).saveIndex(any());
    }

    @Test
    @DisplayName("ingestDocument trích xuất PDF, chia chunk, sinh batch embedding và lưu chỉ mục thành công")
    void ingestDocument_ValidPdf_SavesVectorIndexAndReturnsMetadata() {
        Document pdfDoc = Document.builder()
                .documentId(20)
                .title("Giáo trình Trí tuệ nhân tạo")
                .filePath("uuid_ai_textbook.pdf")
                .build();

        Resource dummyResource = new ByteArrayResource("pdf-bytes".getBytes());
        List<PdfTextExtractorService.PageContent> pages = List.of(
                new PdfTextExtractorService.PageContent(1, "Nội dung trang 1"),
                new PdfTextExtractorService.PageContent(2, "Nội dung trang 2"));

        DocumentChunk chunk1 = DocumentChunk.builder()
                .chunkId("doc-20-p1-c0").documentId(20).pageNumber(1).chunkIndex(0)
                .content("Nội dung trang 1").build();
        DocumentChunk chunk2 = DocumentChunk.builder()
                .chunkId("doc-20-p2-c1").documentId(20).pageNumber(2).chunkIndex(1)
                .content("Nội dung trang 2").build();

        when(documentService.findById(20)).thenReturn(pdfDoc);
        when(fileStorageService.loadFileAsResource("uuid_ai_textbook.pdf")).thenReturn(dummyResource);
        when(pdfTextExtractorService.extractPages(dummyResource)).thenReturn(pages);
        when(textChunkerService.chunkPages(20, pages)).thenReturn(List.of(chunk1, chunk2));
        when(geminiClientService.embedDocumentsBatch(List.of("Nội dung trang 1", "Nội dung trang 2")))
                .thenReturn(List.of(new double[]{0.1, 0.9}, new double[]{0.8, 0.2}));
        when(geminiClientService.getEmbeddingModelName()).thenReturn("gemini-embedding-001");

        IngestResponse response = ragChatService.ingestDocument(20);

        assertNotNull(response);
        assertEquals(20, response.getDocumentId());
        assertEquals("Giáo trình Trí tuệ nhân tạo", response.getDocumentTitle());
        assertEquals(2, response.getTotalPages());
        assertEquals(2, response.getTotalChunks());
        assertEquals("gemini-embedding-001", response.getEmbeddingModel());

        ArgumentCaptor<DocumentVectorIndex> indexCaptor = ArgumentCaptor.forClass(DocumentVectorIndex.class);
        verify(vectorStoreService).saveIndex(indexCaptor.capture());

        DocumentVectorIndex savedIndex = indexCaptor.getValue();
        assertEquals(20, savedIndex.getDocumentId());
        assertEquals(2, savedIndex.getChunks().size());
        assertArrayEquals(new double[]{0.1, 0.9}, savedIndex.getChunks().get(0).getEmbedding(), 1e-9);
        assertArrayEquals(new double[]{0.8, 0.2}, savedIndex.getChunks().get(1).getEmbedding(), 1e-9);
    }

    @Test
    @DisplayName("chatWithDocument khi tài liệu chưa được ingest ném ResourceConflictException (HTTP 409)")
    void chatWithDocument_NotIndexedYet_ThrowsResourceConflictException() {
        Document pdfDoc = Document.builder()
                .documentId(30)
                .title("Sách chưa index")
                .filePath("uuid_unindexed.pdf")
                .build();

        when(documentService.findById(30)).thenReturn(pdfDoc);
        when(vectorStoreService.getIndex(30)).thenReturn(Optional.empty());

        ChatRequest request = ChatRequest.builder().question("Tài liệu này nói về gì?").build();

        assertThrows(ResourceConflictException.class,
                () -> ragChatService.chatWithDocument(30, request));

        verify(geminiClientService, never()).embedQuery(anyString());
        verify(geminiClientService, never()).generateAnswer(anyString(), anyString());
    }

    @Test
    @DisplayName("chatWithDocument khi không có chunk nào đạt ngưỡng tương đồng trả về thông báo an toàn mà không gọi LLM")
    void chatWithDocument_NoChunksAboveMinScore_ReturnsSafeFallbackWithoutCallingLlm() {
        Document pdfDoc = Document.builder()
                .documentId(35)
                .title("Giáo trình Mạng máy tính")
                .filePath("uuid_network.pdf")
                .build();

        DocumentChunk existingChunk = DocumentChunk.builder()
                .chunkId("doc-35-p1-c0").documentId(35).pageNumber(1).chunkIndex(0)
                .content("Giao thức TCP/IP").embedding(new double[]{1.0, 0.0}).build();

        DocumentVectorIndex index = DocumentVectorIndex.builder()
                .documentId(35)
                .filePath("uuid_network.pdf")
                .totalPages(5)
                .indexedAt(LocalDateTime.now())
                .chunks(List.of(existingChunk))
                .build();

        when(documentService.findById(35)).thenReturn(pdfDoc);
        when(vectorStoreService.getIndex(35)).thenReturn(Optional.of(index));
        when(geminiClientService.embedQuery("Công thức nấu phở bò?")).thenReturn(new double[]{0.0, 1.0});
        when(vectorStoreService.searchTopK(eq(35), any(double[].class), anyInt(), anyDouble()))
                .thenReturn(List.of());
        when(geminiClientService.getChatModelName()).thenReturn("gemini-2.5-flash");

        ChatResponse response = ragChatService.chatWithDocument(
                35, ChatRequest.builder().question("Công thức nấu phở bò?").build());

        assertNotNull(response);
        assertTrue(response.getCitations().isEmpty());
        assertTrue(response.getAnswer().contains("Không tìm thấy thông tin liên quan"));
        verify(geminiClientService, never()).generateAnswer(anyString(), anyString());
    }

    @Test
    @DisplayName("chatWithDocument gắn đúng nhãn [Trang X] vào prompt, gọi Gemini LLM và cắt gọn snippet trích dẫn ~240 ký tự")
    void chatWithDocument_MatchingChunks_GeneratesAnswerAndTruncatedCitations() {
        Document pdfDoc = Document.builder()
                .documentId(40)
                .title("Kiến trúc Phần mềm Hiện đại")
                .author("Nguyễn Văn A")
                .filePath("uuid_clean_arch.pdf")
                .build();

        String longChunkText = "Kiến trúc phân lớp nghiêm ngặt yêu cầu tách biệt hoàn toàn giữa tầng điều khiển "
                + "Controller, tầng xử lý nghiệp vụ Service và tầng truy cập dữ liệu Repository. "
                + "Mọi dữ liệu trao đổi với phía giao diện đều bắt buộc đi qua đối tượng DTO và bọc trong cấu trúc "
                + "chuẩn hóa ApiResponse để đảm bảo tính nhất quán trên toàn hệ thống.";

        DocumentChunk chunkPage5 = DocumentChunk.builder()
                .chunkId("doc-40-p5-c2").documentId(40).pageNumber(5).chunkIndex(2)
                .content(longChunkText).embedding(new double[]{0.9, 0.1}).build();
        DocumentChunk chunkPage12 = DocumentChunk.builder()
                .chunkId("doc-40-p12-c8").documentId(40).pageNumber(12).chunkIndex(8)
                .content("Mọi ngoại lệ đều được xử lý tập trung tại GlobalExceptionHandler.")
                .embedding(new double[]{0.7, 0.3}).build();

        DocumentVectorIndex index = DocumentVectorIndex.builder()
                .documentId(40)
                .filePath("uuid_clean_arch.pdf")
                .totalPages(20)
                .indexedAt(LocalDateTime.now())
                .chunks(List.of(chunkPage5, chunkPage12))
                .build();

        when(documentService.findById(40)).thenReturn(pdfDoc);
        when(vectorStoreService.getIndex(40)).thenReturn(Optional.of(index));
        when(geminiClientService.embedQuery("Quy tắc phân lớp được thiết kế như thế nào?"))
                .thenReturn(new double[]{0.95, 0.05});
        when(vectorStoreService.searchTopK(eq(40), any(double[].class), eq(3), anyDouble()))
                .thenReturn(List.of(
                        new VectorStoreService.ScoredChunk(chunkPage5, 0.9123456),
                        new VectorStoreService.ScoredChunk(chunkPage12, 0.7654321)));
        when(geminiClientService.getChatModelName()).thenReturn("gemini-2.5-flash");
        when(geminiClientService.generateAnswer(anyString(), anyString()))
                .thenReturn("Hệ thống tách biệt Controller, Service và Repository [Trang 5], đồng thời chuẩn hóa lỗi qua GlobalExceptionHandler [Trang 12].");

        ChatRequest request = ChatRequest.builder()
                .question("  Quy tắc phân lớp được thiết kế như thế nào?  ")
                .topK(3)
                .build();

        ChatResponse response = ragChatService.chatWithDocument(40, request);

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(geminiClientService).generateAnswer(anyString(), promptCaptor.capture());
        String sentPrompt = promptCaptor.getValue();
        assertTrue(sentPrompt.contains("[Trang 5]"));
        assertTrue(sentPrompt.contains("[Trang 12]"));
        assertTrue(sentPrompt.contains("Kiến trúc Phần mềm Hiện đại"));

        assertEquals(40, response.getDocumentId());
        assertEquals("Quy tắc phân lớp được thiết kế như thế nào?", response.getQuestion());
        assertEquals("gemini-2.5-flash", response.getModel());
        assertEquals(2, response.getCitations().size());

        assertEquals(5, response.getCitations().get(0).getPageNumber());
        assertEquals(2, response.getCitations().get(0).getChunkIndex());
        assertEquals(0.9123, response.getCitations().get(0).getScore(), 1e-6);
        assertTrue(response.getCitations().get(0).getSnippet().endsWith("..."));
        assertTrue(response.getCitations().get(0).getSnippet().length() <= 243);

        assertEquals(12, response.getCitations().get(1).getPageNumber());
        assertEquals(0.7654, response.getCitations().get(1).getScore(), 1e-6);
    }

    @Test
    @DisplayName("ingestDocument chặn gọi trùng đồng thời cùng documentId bằng 409 Conflict và giải phóng khóa trong finally")
    void ingestDocument_ConcurrentSameDocumentId_ThrowsConflict409AndReleasesLockInFinally() {
        Document pdfDoc = Document.builder()
                .documentId(77)
                .title("Sách kiểm thử đồng thời")
                .filePath("uuid_concurrent.pdf")
                .build();

        Resource dummyResource = new ByteArrayResource("pdf-bytes".getBytes());
        List<PdfTextExtractorService.PageContent> pages = List.of(
                new PdfTextExtractorService.PageContent(1, "Nội dung trang 1"));
        DocumentChunk chunk = DocumentChunk.builder()
                .chunkId("doc-77-p1-c0").documentId(77).pageNumber(1).chunkIndex(0)
                .content("Nội dung trang 1").build();

        when(documentService.findById(77)).thenReturn(pdfDoc);
        when(fileStorageService.loadFileAsResource("uuid_concurrent.pdf")).thenReturn(dummyResource);
        when(pdfTextExtractorService.extractPages(dummyResource)).thenReturn(pages);
        when(textChunkerService.chunkPages(77, pages)).thenReturn(List.of(chunk));
        when(geminiClientService.getEmbeddingModelName()).thenReturn("gemini-embedding-001");

        // Khi luồng 1 đang ở giữa bước gọi Gemini Embedding, giả lập luồng 2 gọi ingest cùng documentId = 77
        when(geminiClientService.embedDocumentsBatch(List.of("Nội dung trang 1")))
                .thenAnswer(invocation -> {
                    assertThrows(ResourceConflictException.class,
                            () -> ragChatService.ingestDocument(77),
                            "Luồng thứ 2 gọi trùng documentId đang ingest phải bị chặn ngay bằng 409 Conflict");
                    return List.of(new double[]{0.5, 0.5});
                });

        IngestResponse firstRun = ragChatService.ingestDocument(77);
        assertNotNull(firstRun);
        assertEquals(77, firstRun.getDocumentId());

        // Sau khi luồng 1 kết thúc (finally đã mở khóa), gọi re-index lại cho documentId = 77 phải chạy bình thường
        doReturn(List.of(new double[]{0.6, 0.4}))
                .when(geminiClientService)
                .embedDocumentsBatch(List.of("Nội dung trang 1"));
        IngestResponse secondRun = ragChatService.ingestDocument(77);
        assertNotNull(secondRun);
        assertEquals(1, secondRun.getTotalChunks());
    }
}
