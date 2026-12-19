package com.example.elibrary.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentChunk {
    private String chunkId;
    private Integer documentId;
    private int pageNumber;
    private int chunkIndex;
    private String content;
    private double[] embedding;
}
