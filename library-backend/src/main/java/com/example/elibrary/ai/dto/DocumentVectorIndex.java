package com.example.elibrary.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentVectorIndex {
    private Integer documentId;
    private String filePath;
    private String embeddingModel;
    private int totalPages;
    private LocalDateTime indexedAt;

    @Builder.Default
    private List<DocumentChunk> chunks = new ArrayList<>();
}
