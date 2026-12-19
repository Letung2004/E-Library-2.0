package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.ai.dto.DocumentChunk;
import com.example.elibrary.ai.dto.DocumentVectorIndex;
import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.FileStorageException;
import com.example.elibrary.document.event.DocumentDeletedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class VectorStoreService {

    public record ScoredChunk(DocumentChunk chunk, double score) {
    }

    private final Path vectorStoreLocation;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<Integer, DocumentVectorIndex> indexCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Object> documentLocks = new ConcurrentHashMap<>();

    @Autowired
    public VectorStoreService(GeminiProperties properties, ObjectMapper objectMapper) {
        this(resolveStorePath(properties), objectMapper);
    }

    public VectorStoreService(Path storeDir, ObjectMapper objectMapper) {
        if (storeDir == null) {
            throw new IllegalArgumentException("Thư mục lưu trữ Vector Store không được null");
        }
        this.vectorStoreLocation = storeDir.toAbsolutePath().normalize();
        this.objectMapper = configureMapper(objectMapper);

        try {
            Files.createDirectories(this.vectorStoreLocation);
            log.info("Vector store directory initialized at: {}", this.vectorStoreLocation);
        } catch (IOException ex) {
            log.error("Could not create vector store directory at {}", this.vectorStoreLocation, ex);
            throw new FileStorageException("Không thể khởi tạo thư mục lưu trữ Vector Store", ex);
        }
    }

    private static Path resolveStorePath(GeminiProperties properties) {
        String configuredDir = (properties != null && properties.getRag() != null
                && StringUtils.hasText(properties.getRag().getVectorStoreDir()))
                ? properties.getRag().getVectorStoreDir().trim()
                : "vector-store";
        return Paths.get(configuredDir);
    }

    private static ObjectMapper configureMapper(ObjectMapper baseMapper) {
        ObjectMapper mapper = (baseMapper != null) ? baseMapper.copy() : new ObjectMapper();
        mapper.findAndRegisterModules();
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    public void saveIndex(DocumentVectorIndex index) {
        if (index == null || index.getDocumentId() == null) {
            throw new BadRequestException("Chỉ mục vector hoặc documentId không hợp lệ");
        }

        Integer docId = index.getDocumentId();
        Object lock = documentLocks.computeIfAbsent(docId, key -> new Object());

        synchronized (lock) {
            Path targetFile = resolveDocFilePath(docId);
            Path tempFile = resolveTempFilePath(docId);

            try {
                byte[] jsonBytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(index);
                Files.write(tempFile, jsonBytes);

                try {
                    Files.move(tempFile, targetFile,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
                }

                indexCache.put(docId, index);
                log.info("Saved vector index for document {} ({} chunks) at {}",
                        docId,
                        index.getChunks() != null ? index.getChunks().size() : 0,
                        targetFile.getFileName());
            } catch (IOException ex) {
                log.error("Failed to save vector index for document {}", docId, ex);
                throw new FileStorageException("Không thể lưu dữ liệu chỉ mục AI cho tài liệu ID: " + docId, ex);
            } finally {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Bỏ qua lỗi xóa tệp tạm nếu đã move thành công
                }
            }
        }
    }

    public Optional<DocumentVectorIndex> getIndex(Integer documentId) {
        if (documentId == null) {
            return Optional.empty();
        }

        DocumentVectorIndex cached = indexCache.get(documentId);
        if (cached != null) {
            return Optional.of(cached);
        }

        Object lock = documentLocks.computeIfAbsent(documentId, key -> new Object());
        synchronized (lock) {
            cached = indexCache.get(documentId);
            if (cached != null) {
                return Optional.of(cached);
            }

            Path targetFile = resolveDocFilePath(documentId);
            if (!Files.exists(targetFile)) {
                return Optional.empty();
            }

            try {
                DocumentVectorIndex loaded = objectMapper.readValue(targetFile.toFile(), DocumentVectorIndex.class);
                indexCache.put(documentId, loaded);
                log.debug("Lazy-loaded vector index for document {} from disk", documentId);
                return Optional.of(loaded);
            } catch (IOException ex) {
                log.error("Failed to read vector index file for document {}", documentId, ex);
                throw new FileStorageException("Không thể đọc dữ liệu chỉ mục AI của tài liệu ID: " + documentId, ex);
            }
        }
    }

    public boolean isIndexed(Integer documentId) {
        if (documentId == null) {
            return false;
        }
        return indexCache.containsKey(documentId) || Files.exists(resolveDocFilePath(documentId));
    }

    public boolean deleteIndex(Integer documentId) {
        if (documentId == null) {
            return false;
        }

        Object lock = documentLocks.computeIfAbsent(documentId, key -> new Object());
        synchronized (lock) {
            indexCache.remove(documentId);
            Path targetFile = resolveDocFilePath(documentId);
            try {
                return Files.deleteIfExists(targetFile);
            } catch (IOException ex) {
                log.error("Could not delete vector index file for document {}", documentId, ex);
                return false;
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDocumentDeleted(DocumentDeletedEvent event) {
        if (event == null || event.documentId() == null) {
            return;
        }
        boolean removed = deleteIndex(event.documentId());
        log.info("Processed DocumentDeletedEvent for document ID {}: vector index removed={}",
                event.documentId(), removed);
    }

    public List<ScoredChunk> searchTopK(Integer documentId,
                                        double[] queryVector,
                                        int topK,
                                        double minScore) {
        if (documentId == null || queryVector == null || queryVector.length == 0 || topK <= 0) {
            return List.of();
        }

        Optional<DocumentVectorIndex> optIndex = getIndex(documentId);
        if (optIndex.isEmpty() || optIndex.get().getChunks() == null || optIndex.get().getChunks().isEmpty()) {
            return List.of();
        }

        return optIndex.get().getChunks().stream()
                .filter(chunk -> chunk != null && chunk.getEmbedding() != null && chunk.getEmbedding().length > 0)
                .map(chunk -> new ScoredChunk(chunk, cosineSimilarity(queryVector, chunk.getEmbedding())))
                .filter(scored -> scored.score() >= minScore)
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .toList();
    }

    public static double cosineSimilarity(double[] vectorA, double[] vectorB) {
        if (vectorA == null || vectorB == null
                || vectorA.length == 0
                || vectorA.length != vectorB.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < vectorA.length; i++) {
            double a = vectorA[i];
            double b = vectorB[i];
            dotProduct += a * b;
            normA += a * a;
            normB += b * b;
        }

        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }

        double similarity = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
        if (Double.isNaN(similarity) || Double.isInfinite(similarity)) {
            return 0.0;
        }

        return Math.max(-1.0, Math.min(1.0, similarity));
    }

    private Path resolveDocFilePath(Integer documentId) {
        Path filePath = this.vectorStoreLocation.resolve("doc-" + documentId + ".json").normalize();
        if (!filePath.startsWith(this.vectorStoreLocation)) {
            throw new BadRequestException("Đường dẫn tệp chỉ mục vector không hợp lệ");
        }
        return filePath;
    }

    private Path resolveTempFilePath(Integer documentId) {
        Path tempPath = this.vectorStoreLocation
                .resolve("doc-" + documentId + ".json." + UUID.randomUUID() + ".tmp")
                .normalize();
        if (!tempPath.startsWith(this.vectorStoreLocation)) {
            throw new BadRequestException("Đường dẫn tệp tạm chỉ mục vector không hợp lệ");
        }
        return tempPath;
    }
}
