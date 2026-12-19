package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.ai.dto.ChatRequest;
import com.example.elibrary.ai.dto.ChatResponse;
import com.example.elibrary.ai.dto.CitationDto;
import com.example.elibrary.ai.dto.DocumentChunk;
import com.example.elibrary.ai.dto.DocumentVectorIndex;
import com.example.elibrary.ai.dto.IndexStatusResponse;
import com.example.elibrary.ai.dto.IngestResponse;
import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.common.storage.FileStorageService;
import com.example.elibrary.document.model.Document;
import com.example.elibrary.document.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class RagChatService {

    private static final int CITATION_SNIPPET_MAX_LENGTH = 240;
    private static final String NO_RELEVANT_CONTEXT_ANSWER =
            "Không tìm thấy thông tin liên quan đến câu hỏi của bạn trong nội dung tài liệu này.";

    private static final String RAG_SYSTEM_INSTRUCTION = """
            Bạn là trợ lý học thuật thông minh của hệ thống thư viện số E-Library.
            Quy tắc bắt buộc khi trả lời:
            1. Chỉ trả lời dựa trên các đoạn trích ngữ cảnh được cung cấp từ tài liệu bên dưới. Tuyệt đối không tự suy diễn hoặc bịa đặt thông tin nằm ngoài ngữ cảnh.
            2. Luôn gắn trích dẫn số trang theo định dạng [Trang X] ngay sau ý hoặc thông tin được lấy từ đoạn trích tương ứng.
            3. Nếu các đoạn trích được cung cấp không chứa đủ thông tin để trả lời câu hỏi, hãy thông báo trung thực rằng tài liệu không đề cập đến nội dung này.
            4. Trình bày câu trả lời bằng tiếng Việt rõ ràng, mạch lạc, súc tích và dễ đọc.
            """;

    private final DocumentService documentService;
    private final FileStorageService fileStorageService;
    private final PdfTextExtractorService pdfTextExtractorService;
    private final TextChunkerService textChunkerService;
    private final GeminiClientService geminiClientService;
    private final VectorStoreService vectorStoreService;
    private final GeminiProperties properties;
    private final Set<Integer> ingestingDocumentIds = ConcurrentHashMap.newKeySet();

    public IndexStatusResponse getIndexStatus(Integer documentId) {
        Document doc = documentService.findById(documentId);
        boolean pdfSupported = isPdfFile(doc.getFilePath());
        boolean aiConfigured = geminiClientService.isConfigured();

        Optional<DocumentVectorIndex> indexOpt = pdfSupported
                ? findValidIndex(documentId, doc)
                : Optional.empty();

        return IndexStatusResponse.builder()
                .documentId(doc.getDocumentId())
                .pdfSupported(pdfSupported)
                .indexed(indexOpt.isPresent())
                .aiConfigured(aiConfigured)
                .totalPages(indexOpt.map(DocumentVectorIndex::getTotalPages).orElse(0))
                .totalChunks(indexOpt.map(idx -> idx.getChunks() != null ? idx.getChunks().size() : 0).orElse(0))
                .indexedAt(indexOpt.map(DocumentVectorIndex::getIndexedAt).orElse(null))
                .build();
    }

    public IngestResponse ingestDocument(Integer documentId) {
        if (documentId == null) {
            throw new BadRequestException("ID tài liệu không được để trống");
        }
        if (!ingestingDocumentIds.add(documentId)) {
            throw new ResourceConflictException(
                    "Tài liệu này đang được lập chỉ mục AI bởi một tiến trình khác. Vui lòng chờ hoàn tất.");
        }

        try {
            log.info("Starting AI RAG ingestion for document ID: {}", documentId);
            geminiClientService.requireApiKey();

            Document doc = documentService.findById(documentId);
            validatePdfSupported(doc);

            Resource pdfResource = fileStorageService.loadFileAsResource(doc.getFilePath());
            List<PdfTextExtractorService.PageContent> pages = pdfTextExtractorService.extractPages(pdfResource);
            List<DocumentChunk> chunks = textChunkerService.chunkPages(documentId, pages);

            if (chunks.isEmpty()) {
                throw new BadRequestException("Không trích xuất được đoạn văn bản hợp lệ nào từ tệp PDF");
            }

            List<String> chunkTexts = chunks.stream()
                    .map(DocumentChunk::getContent)
                    .toList();
            List<double[]> embeddings = geminiClientService.embedDocumentsBatch(chunkTexts);

            for (int i = 0; i < chunks.size(); i++) {
                chunks.get(i).setEmbedding(embeddings.get(i));
            }

            String embeddingModel = geminiClientService.getEmbeddingModelName();
            LocalDateTime indexedAt = LocalDateTime.now();

            DocumentVectorIndex vectorIndex = DocumentVectorIndex.builder()
                    .documentId(doc.getDocumentId())
                    .filePath(doc.getFilePath())
                    .embeddingModel(embeddingModel)
                    .totalPages(pages.size())
                    .indexedAt(indexedAt)
                    .chunks(chunks)
                    .build();

            vectorStoreService.saveIndex(vectorIndex);
            log.info("Completed AI RAG ingestion for document ID: {} ({} pages, {} chunks)",
                    documentId, pages.size(), chunks.size());

            return IngestResponse.builder()
                    .documentId(doc.getDocumentId())
                    .documentTitle(doc.getTitle())
                    .totalPages(pages.size())
                    .totalChunks(chunks.size())
                    .embeddingModel(embeddingModel)
                    .indexedAt(indexedAt)
                    .build();
        } finally {
            ingestingDocumentIds.remove(documentId);
        }
    }

    public ChatResponse chatWithDocument(Integer documentId, ChatRequest request) {
        log.info("Processing AI RAG chat for document ID: {}", documentId);
        geminiClientService.requireApiKey();

        Document doc = documentService.findById(documentId);
        validatePdfSupported(doc);

        Optional<DocumentVectorIndex> indexOpt = findValidIndex(documentId, doc);
        if (indexOpt.isEmpty() || indexOpt.get().getChunks() == null || indexOpt.get().getChunks().isEmpty()) {
            throw new ResourceConflictException(
                    "Tài liệu này chưa được lập chỉ mục AI. Vui lòng yêu cầu Quản trị viên lập chỉ mục trước khi hỏi đáp.");
        }

        String question = request.getQuestion().trim();
        int topK = resolveTopK(request.getTopK());
        double minScore = resolveMinSimilarityScore();

        double[] queryVector = geminiClientService.embedQuery(question);
        List<VectorStoreService.ScoredChunk> matchedChunks =
                vectorStoreService.searchTopK(documentId, queryVector, topK, minScore);

        String chatModel = geminiClientService.getChatModelName();
        if (matchedChunks.isEmpty()) {
            log.info("No chunks exceeded similarity threshold ({}) for document ID: {}", minScore, documentId);
            return ChatResponse.builder()
                    .documentId(documentId)
                    .question(question)
                    .answer(NO_RELEVANT_CONTEXT_ANSWER)
                    .citations(List.of())
                    .model(chatModel)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String userPrompt = buildGroundedUserPrompt(doc, matchedChunks, question);
        String answer = geminiClientService.generateAnswer(RAG_SYSTEM_INSTRUCTION, userPrompt);

        List<CitationDto> citations = matchedChunks.stream()
                .map(scored -> CitationDto.builder()
                        .pageNumber(scored.chunk().getPageNumber())
                        .chunkIndex(scored.chunk().getChunkIndex())
                        .snippet(truncateSnippet(scored.chunk().getContent(), CITATION_SNIPPET_MAX_LENGTH))
                        .score(roundTo4Decimals(scored.score()))
                        .build())
                .toList();

        return ChatResponse.builder()
                .documentId(documentId)
                .question(question)
                .answer(answer)
                .citations(citations)
                .model(chatModel)
                .timestamp(LocalDateTime.now())
                .build();
    }

    private Optional<DocumentVectorIndex> findValidIndex(Integer documentId, Document doc) {
        Optional<DocumentVectorIndex> indexOpt = vectorStoreService.getIndex(documentId);
        if (indexOpt.isEmpty()) {
            return Optional.empty();
        }
        DocumentVectorIndex index = indexOpt.get();
        if (StringUtils.hasText(index.getFilePath())
                && StringUtils.hasText(doc.getFilePath())
                && !index.getFilePath().equals(doc.getFilePath())) {
            return Optional.empty();
        }
        return indexOpt;
    }

    private void validatePdfSupported(Document doc) {
        if (!isPdfFile(doc.getFilePath())) {
            throw new BadRequestException("Tính năng hỏi đáp AI hiện chỉ hỗ trợ tài liệu định dạng PDF");
        }
    }

    static boolean isPdfFile(String filePath) {
        return StringUtils.hasText(filePath)
                && filePath.trim().toLowerCase(Locale.ROOT).endsWith(".pdf");
    }

    private int resolveTopK(Integer requestedTopK) {
        if (requestedTopK != null && requestedTopK > 0) {
            return Math.min(10, requestedTopK);
        }
        int configured = (properties.getRag() != null && properties.getRag().getDefaultTopK() > 0)
                ? properties.getRag().getDefaultTopK()
                : 5;
        return Math.min(10, configured);
    }

    private double resolveMinSimilarityScore() {
        return properties.getRag() != null ? properties.getRag().getMinSimilarityScore() : 0.25;
    }

    private String buildGroundedUserPrompt(Document doc,
                                           List<VectorStoreService.ScoredChunk> matchedChunks,
                                           String question) {
        StringBuilder sb = new StringBuilder();
        sb.append("Thông tin tài liệu:\n");
        sb.append("- Tiêu đề: ").append(doc.getTitle()).append('\n');
        if (StringUtils.hasText(doc.getAuthor())) {
            sb.append("- Tác giả: ").append(doc.getAuthor()).append('\n');
        }
        sb.append("\nCác đoạn trích ngữ cảnh từ tài liệu:\n\n");

        for (int i = 0; i < matchedChunks.size(); i++) {
            DocumentChunk chunk = matchedChunks.get(i).chunk();
            sb.append("--- Đoạn trích ").append(i + 1)
                    .append(" [Trang ").append(chunk.getPageNumber()).append("] ---\n")
                    .append(chunk.getContent())
                    .append("\n\n");
        }

        sb.append("Câu hỏi của độc giả: ").append(question);
        return sb.toString();
    }

    static String truncateSnippet(String content, int maxLength) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        String singleLine = content.replaceAll("\\s+", " ").trim();
        if (singleLine.length() <= maxLength) {
            return singleLine;
        }

        int cutIndex = maxLength;
        int lastSpace = singleLine.lastIndexOf(' ', maxLength);
        if (lastSpace >= (int) (maxLength * 0.7)) {
            cutIndex = lastSpace;
        }
        return singleLine.substring(0, cutIndex).trim() + "...";
    }

    private static double roundTo4Decimals(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
