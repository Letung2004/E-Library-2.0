package com.example.elibrary.report.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DashboardStatsDto {
    private long totalUsers;
    private long totalDocuments;
    private long totalCategories;
}