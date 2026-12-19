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
public class IndexStatusResponse {
    private Integer documentId;
    private boolean pdfSupported;
    private boolean indexed;
    private boolean aiConfigured;
    private int totalPages;
    private int totalChunks;
    private LocalDateTime indexedAt;
}
