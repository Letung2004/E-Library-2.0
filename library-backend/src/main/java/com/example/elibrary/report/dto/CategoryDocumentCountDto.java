package com.example.elibrary.report.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDocumentCountDto {
    private String categoryName;
    private long documentCount;
}