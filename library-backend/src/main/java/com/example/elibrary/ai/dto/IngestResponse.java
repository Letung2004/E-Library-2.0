package com.example.elibrary.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestResponse {
    private Integer documentId;
    private String documentTitle;
    private int totalPages;
    private int totalChunks;
    private String embeddingModel;
    private LocalDateTime indexedAt;
}
