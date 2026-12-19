package com.example.elibrary.ai.service;

import com.example.elibrary.ai.dto.DocumentChunk;
import com.example.elibrary.ai.dto.DocumentVectorIndex;
import com.example.elibrary.document.event.DocumentDeletedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VectorStoreServiceTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("cosineSimilarity tính chính xác độ tương đồng cho các cặp vector chuẩn, trực giao và ngược hướng")
    void cosineSimilarity_StandardVectors_ReturnsAccurateValues() {
        assertEquals(1.0,
                VectorStoreService.cosineSimilarity(new double[]{1.0, 2.0, 3.0}, new double[]{2.0, 4.0, 6.0}),
                1e-9);
        assertEquals(0.0,
                VectorStoreService.cosineSimilarity(new double[]{1.0, 0.0, 0.0}, new double[]{0.0, 5.0, 0.0}),
                1e-9);
        assertEquals(-1.0,
                VectorStoreService.cosineSimilarity(new double[]{1.0, -2.0}, new double[]{-3.0, 6.0}),
                1e-9);
        assertEquals(1.0 / Math.sqrt(2.0),
                VectorStoreService.cosineSimilarity(new double[]{1.0, 0.0}, new double[]{1.0, 1.0}),
                1e-9);
    }

    @Test
    @DisplayName("cosineSimilarity xử lý an toàn vector null, rỗng, lệch chiều và vector 0 (trả về 0.0, không NaN)")
    void cosineSimilarity_EdgeCases_ReturnsZeroSafely() {
        assertEquals(0.0, VectorStoreService.cosineSimilarity(null, new double[]{1.0, 2.0}));
        assertEquals(0.0, VectorStoreService.cosineSimilarity(new double[]{1.0, 2.0}, null));
        assertEquals(0.0, VectorStoreService.cosineSimilarity(new double[]{}, new double[]{}));
        assertEquals(0.0, VectorStoreService.cosineSimilarity(new double[]{1.0, 2.0}, new double[]{1.0, 2.0, 3.0}));
        assertEquals(0.0, VectorStoreService.cosineSimilarity(new double[]{0.0, 0.0, 0.0}, new double[]{1.0, 2.0, 3.0}));
    }

    @Test
    @DisplayName("Lưu chỉ mục ghi nguyên tử ra doc-{id}.json (không sót file .tmp) và nạp lại đầy đủ khi khởi tạo instance mới")
    void saveAndReloadIndex_AcrossInstances_PersistsJsonCleanly(@TempDir Path isolatedDir) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        VectorStoreService writerStore = new VectorStoreService(isolatedDir, mapper);

        LocalDateTime indexedTime = LocalDateTime.of(2026, 12, 18, 20, 15, 0);
        DocumentChunk chunk1 = DocumentChunk.builder()
                .chunkId("doc-101-p1-c0")
                .documentId(101)
                .pageNumber(1)
                .chunkIndex(0)
                .content("Giới thiệu tổng quan về kiến trúc hệ thống E-Library tiếng Việt.")
                .embedding(new double[]{0.8, 0.6, 0.0})
                .build();
        DocumentChunk chunk2 = DocumentChunk.builder()
                .chunkId("doc-101-p2-c1")
                .documentId(101)
                .pageNumber(2)
                .chunkIndex(1)
                .content("Hướng dẫn bảo mật xác thực người dùng bằng JWT Stateless.")
                .embedding(new double[]{0.0, 0.6, 0.8})
                .build();

        DocumentVectorIndex index = DocumentVectorIndex.builder()
                .documentId(101)
                .filePath("uuid_architecture.pdf")
                .embeddingModel("gemini-embedding-001")
                .totalPages(12)
                .indexedAt(indexedTime)
                .chunks(List.of(chunk1, chunk2))
                .build();

        writerStore.saveIndex(index);

        Path savedJsonFile = isolatedDir.resolve("doc-101.json");
        assertTrue(Files.exists(savedJsonFile), "Tệp doc-101.json phải được tạo trên đĩa");

        try (Stream<Path> files = Files.list(isolatedDir)) {
            boolean hasLeftoverTmp = files.anyMatch(p -> p.getFileName().toString().endsWith(".tmp"));
            assertFalse(hasLeftoverTmp, "Không được để sót tệp tạm .tmp sau khi ghi nguyên tử");
        }

        // Khởi tạo instance mới hoàn toàn (cache RAM rỗng) để giả lập khởi động lại ứng dụng
        VectorStoreService reloadedStore = new VectorStoreService(isolatedDir, mapper);
        assertTrue(reloadedStore.isIndexed(101));
        assertFalse(reloadedStore.isIndexed(999));

        Optional<DocumentVectorIndex> loadedOpt = reloadedStore.getIndex(101);
        assertTrue(loadedOpt.isPresent());
        DocumentVectorIndex loaded = loadedOpt.get();

        assertEquals(101, loaded.getDocumentId());
        assertEquals("uuid_architecture.pdf", loaded.getFilePath());
        assertEquals("gemini-embedding-001", loaded.getEmbeddingModel());
        assertEquals(12, loaded.getTotalPages());
        assertEquals(indexedTime, loaded.getIndexedAt());
        assertEquals(2, loaded.getChunks().size());
        assertEquals("Giới thiệu tổng quan về kiến trúc hệ thống E-Library tiếng Việt.",
                loaded.getChunks().get(0).getContent());
        assertArrayEquals(new double[]{0.8, 0.6, 0.0}, loaded.getChunks().get(0).getEmbedding(), 1e-9);
    }

    @Test
    @DisplayName("searchTopK sắp xếp giảm dần theo độ tương đồng, giới hạn đúng topK và loại bỏ các chunk dưới ngưỡng minScore")
    void searchTopK_SortsBySimilarityAndFiltersBelowMinScore() {
        VectorStoreService store = new VectorStoreService(tempDir, new ObjectMapper());

        DocumentChunk highMatch = DocumentChunk.builder()
                .chunkId("doc-55-p4-c0").documentId(55).pageNumber(4).chunkIndex(0)
                .content("Đoạn khớp cao nhất").embedding(new double[]{1.0, 0.0, 0.0}).build();
        DocumentChunk mediumMatch = DocumentChunk.builder()
                .chunkId("doc-55-p2-c1").documentId(55).pageNumber(2).chunkIndex(1)
                .content("Đoạn khớp trung bình").embedding(new double[]{0.8, 0.6, 0.0}).build();
        DocumentChunk lowMatch = DocumentChunk.builder()
                .chunkId("doc-55-p9-c2").documentId(55).pageNumber(9).chunkIndex(2)
                .content("Đoạn khớp thấp dưới ngưỡng").embedding(new double[]{0.1, 0.99, 0.0}).build();
        DocumentChunk orthogonalNoise = DocumentChunk.builder()
                .chunkId("doc-55-p10-c3").documentId(55).pageNumber(10).chunkIndex(3)
                .content("Đoạn nhiễu không liên quan").embedding(new double[]{0.0, 0.0, 1.0}).build();

        store.saveIndex(DocumentVectorIndex.builder()
                .documentId(55)
                .filePath("sample.pdf")
                .embeddingModel("gemini-embedding-001")
                .totalPages(10)
                .indexedAt(LocalDateTime.now())
                .chunks(List.of(lowMatch, orthogonalNoise, mediumMatch, highMatch))
                .build());

        double[] queryVector = new double[]{1.0, 0.0, 0.0};

        List<VectorStoreService.ScoredChunk> top2 = store.searchTopK(55, queryVector, 2, 0.25);
        assertEquals(2, top2.size());
        assertEquals(4, top2.get(0).chunk().getPageNumber());
        assertEquals(1.0, top2.get(0).score(), 1e-6);
        assertEquals(2, top2.get(1).chunk().getPageNumber());
        assertEquals(0.8, top2.get(1).score(), 1e-6);

        // Với topK = 5 và minScore = 0.25, hai đoạn nhiễu (< 0.25) phải bị loại bỏ
        List<VectorStoreService.ScoredChunk> filtered = store.searchTopK(55, queryVector, 5, 0.25);
        assertEquals(2, filtered.size());

        // Tài liệu chưa lập chỉ mục trả về danh sách rỗng
        assertTrue(store.searchTopK(404, queryVector, 5, 0.25).isEmpty());
    }

    @Test
    @DisplayName("deleteIndex xóa đồng thời dữ liệu trong RAM cache và tệp JSON trên ổ đĩa")
    void deleteIndex_RemovesBothMemoryCacheAndJsonFile() {
        VectorStoreService store = new VectorStoreService(tempDir, new ObjectMapper());
        store.saveIndex(DocumentVectorIndex.builder()
                .documentId(88)
                .filePath("to_delete.pdf")
                .totalPages(1)
                .chunks(List.of())
                .build());

        assertTrue(store.isIndexed(88));
        assertTrue(store.deleteIndex(88));
        assertFalse(store.isIndexed(88));
        assertTrue(store.getIndex(88).isEmpty());
        assertFalse(Files.exists(tempDir.resolve("doc-88.json")));
    }

    @Test
    @DisplayName("onDocumentDeleted tự động dọn sạch chỉ mục AI khi nhận sự kiện xóa tài liệu")
    void onDocumentDeleted_RemovesVectorIndexForDeletedDocument() {
        VectorStoreService store = new VectorStoreService(tempDir, new ObjectMapper());
        store.saveIndex(DocumentVectorIndex.builder()
                .documentId(99)
                .filePath("event_deleted.pdf")
                .totalPages(1)
                .chunks(List.of())
                .build());

        assertTrue(store.isIndexed(99));

        store.onDocumentDeleted(new DocumentDeletedEvent(99));

        assertFalse(store.isIndexed(99));
        assertFalse(Files.exists(tempDir.resolve("doc-99.json")));
    }
}
