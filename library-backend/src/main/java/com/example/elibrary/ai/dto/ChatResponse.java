package com.example.elibrary.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {
    private Integer documentId;
    private String question;
    private String answer;
    private List<CitationDto> citations;
    private String model;
    private LocalDateTime timestamp;
}
