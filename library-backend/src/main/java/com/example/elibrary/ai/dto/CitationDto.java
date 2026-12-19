package com.example.elibrary.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CitationDto {
    private int pageNumber;
    private int chunkIndex;
    private String snippet;
    private double score;
}
