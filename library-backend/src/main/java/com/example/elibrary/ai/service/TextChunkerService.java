package com.example.elibrary.ai.service;

import com.example.elibrary.ai.config.GeminiProperties;
import com.example.elibrary.ai.dto.DocumentChunk;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TextChunkerService {

    private static final int DEFAULT_CHUNK_SIZE = 1000;

    private final GeminiProperties properties;

    public List<DocumentChunk> chunkPages(Integer documentId,
                                          List<PdfTextExtractorService.PageContent> pages) {
        GeminiProperties.Rag rag = properties.getRag();
        return chunkPages(documentId, pages, rag.getChunkSize(), rag.getChunkOverlap());
    }

    public List<DocumentChunk> chunkPages(Integer documentId,
                                          List<PdfTextExtractorService.PageContent> pages,
                                          int chunkSize,
                                          int chunkOverlap) {
        if (pages == null || pages.isEmpty()) {
            return List.of();
        }

        int effectiveChunkSize = chunkSize > 0 ? chunkSize : DEFAULT_CHUNK_SIZE;
        int effectiveOverlap = Math.max(0, chunkOverlap);
        if (effectiveOverlap >= effectiveChunkSize) {
            effectiveOverlap = effectiveChunkSize / 5;
        }

        List<DocumentChunk> chunks = new ArrayList<>();
        int chunkIndex = 0;

        for (PdfTextExtractorService.PageContent page : pages) {
            if (page == null || !StringUtils.hasText(page.text())) {
                continue;
            }

            String text = page.text().trim();
            int pageNumber = page.pageNumber();

            if (text.length() <= effectiveChunkSize) {
                chunks.add(buildChunk(documentId, pageNumber, chunkIndex++, text));
                continue;
            }

            int start = 0;
            int length = text.length();

            while (start < length) {
                while (start < length && Character.isWhitespace(text.charAt(start))) {
                    start++;
                }
                if (start >= length) {
                    break;
                }

                int maxEnd = Math.min(start + effectiveChunkSize, length);
                int end = (maxEnd == length)
                        ? length
                        : findBestBreakPoint(text, start, maxEnd, effectiveChunkSize);

                String slice = text.substring(start, end).trim();
                if (!slice.isEmpty()) {
                    chunks.add(buildChunk(documentId, pageNumber, chunkIndex++, slice));
                }

                if (end >= length) {
                    break;
                }

                start = computeNextStart(text, start, end, effectiveOverlap);
            }
        }

        return chunks;
    }

    private int findBestBreakPoint(String text, int start, int maxEnd, int chunkSize) {
        int preferredMinBreak = start + Math.max(1, (int) (chunkSize * 0.6));

        // 1. Ưu tiên ngắt ở ranh giới đoạn văn (\n\n)
        int paragraphIdx = text.lastIndexOf("\n\n", maxEnd);
        if (paragraphIdx >= preferredMinBreak) {
            return paragraphIdx;
        }

        // 2. Ưu tiên ngắt ở dấu kết thúc câu (. ? ! ;) theo sau bởi khoảng trắng hoặc xuống dòng
        for (int i = maxEnd - 1; i >= preferredMinBreak; i--) {
            char c = text.charAt(i);
            if ((c == '.' || c == '?' || c == '!' || c == ';')
                    && (i + 1 >= text.length() || Character.isWhitespace(text.charAt(i + 1)))) {
                return i + 1;
            }
            if (c == '\n') {
                return i;
            }
        }

        // 3. Ngắt ở khoảng trắng gần nhất để tuyệt đối không cắt ngang từ tiếng Việt
        if (maxEnd < text.length() && Character.isWhitespace(text.charAt(maxEnd))) {
            return maxEnd;
        }
        for (int i = maxEnd - 1; i > start; i--) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }

        // 4. Dự phòng trường hợp chuỗi ký tự liền không có khoảng trắng dài hơn cả chunkSize
        return maxEnd;
    }

    private int computeNextStart(String text, int currentStart, int currentEnd, int overlap) {
        if (overlap <= 0) {
            return currentEnd;
        }

        int rawNextStart = currentEnd - overlap;
        if (rawNextStart <= currentStart) {
            return currentEnd;
        }

        // Căn chỉnh điểm bắt đầu của chunk kế tiếp về đầu từ gần nhất để không mở đầu bằng nửa từ bị cắt
        int aligned = rawNextStart;
        if (aligned > 0
                && !Character.isWhitespace(text.charAt(aligned - 1))
                && !Character.isWhitespace(text.charAt(aligned))) {
            while (aligned < currentEnd && !Character.isWhitespace(text.charAt(aligned))) {
                aligned++;
            }
        }
        while (aligned < currentEnd && Character.isWhitespace(text.charAt(aligned))) {
            aligned++;
        }

        if (aligned > currentStart && aligned < currentEnd) {
            return aligned;
        }

        return currentEnd;
    }

    private DocumentChunk buildChunk(Integer documentId, int pageNumber, int chunkIndex, String content) {
        String docPrefix = documentId != null ? String.valueOf(documentId) : "0";
        return DocumentChunk.builder()
                .chunkId("doc-" + docPrefix + "-p" + pageNumber + "-c" + chunkIndex)
                .documentId(documentId)
                .pageNumber(pageNumber)
                .chunkIndex(chunkIndex)
                .content(content)
                .build();
    }
}
