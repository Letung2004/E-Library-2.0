package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.ai.dto.DocumentChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextChunkerServiceTest {

    private TextChunkerService textChunkerService;

    @BeforeEach
    void setUp() {
        GeminiProperties properties = new GeminiProperties();
        textChunkerService = new TextChunkerService(properties);
    }

    @Test
    @DisplayName("Trang ngắn hơn chunkSize được giữ nguyên thành 1 chunk duy nhất kèm đúng metadata")
    void chunkPages_ShortPage_ProducesSingleChunkWithExactMetadata() {
        String content = "Hệ thống quản lý thư viện số E-Library hỗ trợ tra cứu tài liệu trực tuyến.";
        List<PdfTextExtractorService.PageContent> pages = List.of(
                new PdfTextExtractorService.PageContent(1, content));

        List<DocumentChunk> chunks = textChunkerService.chunkPages(42, pages, 500, 100);

        assertEquals(1, chunks.size());
        DocumentChunk chunk = chunks.get(0);
        assertEquals("doc-42-p1-c0", chunk.getChunkId());
        assertEquals(42, chunk.getDocumentId());
        assertEquals(1, chunk.getPageNumber());
        assertEquals(0, chunk.getChunkIndex());
        assertEquals(content, chunk.getContent());
    }

    @Test
    @DisplayName("Văn bản tiếng Việt dài được chia sliding window có overlap và không cắt đứt giữa từ")
    void chunkPages_LongVietnamesePage_PreservesWholeWordsAndAppliesOverlap() {
        String sentence = "Kiến trúc phân lớp Spring Boot tách biệt rõ tầng điều khiển dịch vụ và lưu trữ dữ liệu.";
        String longText = String.join(" ",
                sentence,
                "Tính năng hỏi đáp tài liệu thông minh sử dụng mô hình ngôn ngữ lớn kết hợp truy xuất ngữ cảnh.",
                "Mỗi đoạn trích đều lưu kèm số trang chính xác để người đọc đối chiếu nguồn gốc thông tin.",
                "Bộ lưu trữ vector nhẹ dùng bộ nhớ đệm kết hợp tệp JSON giúp triển khai nhanh không cần cài đặt thêm cơ sở dữ liệu.");

        Set<String> validVocabulary = new HashSet<>(Arrays.asList(longText.split("\\s+")));

        List<PdfTextExtractorService.PageContent> pages = List.of(
                new PdfTextExtractorService.PageContent(3, longText));

        List<DocumentChunk> chunks = textChunkerService.chunkPages(10, pages, 120, 35);

        assertTrue(chunks.size() >= 3, "Văn bản dài phải được tách thành nhiều chunk");

        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = chunks.get(i);
            assertEquals(10, chunk.getDocumentId());
            assertEquals(3, chunk.getPageNumber());
            assertEquals(i, chunk.getChunkIndex());
            assertTrue(chunk.getContent().length() <= 120,
                    "Độ dài mỗi chunk không được vượt quá chunkSize");

            // Mọi từ trong từng chunk phải là từ nguyên vẹn trong văn bản gốc (không bị cắt ngang từ tiếng Việt)
            String[] words = chunk.getContent().split("\\s+");
            for (String word : words) {
                assertTrue(validVocabulary.contains(word),
                        "Phát hiện từ bị cắt ngang không hợp lệ: '" + word + "'");
            }
        }

        // Kiểm tra tồn tại phần ngữ cảnh chồng lấp (overlap) giữa 2 chunk liên tiếp
        String firstChunk = chunks.get(0).getContent();
        String secondChunk = chunks.get(1).getContent();
        String[] firstWords = firstChunk.split("\\s+");
        String lastWordOfFirstChunk = firstWords[firstWords.length - 1];
        assertTrue(secondChunk.contains(lastWordOfFirstChunk),
                "Chunk kế tiếp phải chứa phần từ chồng lấp (overlap) từ cuối chunk trước");
    }

    @Test
    @DisplayName("Bỏ qua trang trống/trang bìa không chữ nhưng vẫn bảo toàn chính xác số trang (pageNumber) của các trang sau")
    void chunkPages_SkipsBlankPagesAndPreservesExactPageNumbers() {
        List<PdfTextExtractorService.PageContent> pages = List.of(
                new PdfTextExtractorService.PageContent(1, ""),
                new PdfTextExtractorService.PageContent(2, "Nội dung chương mở đầu tại trang hai."),
                new PdfTextExtractorService.PageContent(3, "   \n\t  "),
                new PdfTextExtractorService.PageContent(4, "Nội dung tổng kết tại trang bốn."));

        List<DocumentChunk> chunks = textChunkerService.chunkPages(7, pages, 200, 40);

        assertEquals(2, chunks.size());

        assertEquals(2, chunks.get(0).getPageNumber());
        assertEquals(0, chunks.get(0).getChunkIndex());
        assertEquals("doc-7-p2-c0", chunks.get(0).getChunkId());

        assertEquals(4, chunks.get(1).getPageNumber());
        assertEquals(1, chunks.get(1).getChunkIndex());
        assertEquals("doc-7-p4-c1", chunks.get(1).getChunkId());
    }

    @Test
    @DisplayName("Tham số overlap lớn hơn hoặc bằng chunkSize vẫn tự động điều chỉnh an toàn không gây vòng lặp vô hạn")
    void chunkPages_OverlapGreaterOrEqualChunkSize_ClampsSafelyWithoutInfiniteLoop() {
        String text = "Một hai ba bốn năm sáu bảy tám chín mười mười một mười hai mười ba mười bốn mười lăm.";
        List<PdfTextExtractorService.PageContent> pages = List.of(
                new PdfTextExtractorService.PageContent(1, text));

        List<DocumentChunk> chunks = textChunkerService.chunkPages(1, pages, 30, 50);

        assertFalse(chunks.isEmpty());
        assertTrue(chunks.get(0).getContent().startsWith("Một"));
        assertTrue(chunks.get(chunks.size() - 1).getContent().endsWith("lăm."));
    }
}
