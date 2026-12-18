package com.example.elibrary.report.controller;

import com.example.elibrary.common.dto.ApiResponse;
import com.example.elibrary.report.dto.CategoryDocumentCountDto;
import com.example.elibrary.report.dto.DashboardStatsDto;
import com.example.elibrary.report.service.ReportService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.PrintWriter;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/reports")
@PreAuthorize("hasRole('QUAN_TRI_VIEN')")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardStatsDto>> getDashboardStats() {
        DashboardStatsDto stats = reportService.getDashboardStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    @GetMapping("/export/users")
    public void exportUsersCsv(HttpServletResponse response) throws IOException {
        String currentDateTime = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
        String fileName = "users_report_" + currentDateTime + ".csv";

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"");
        response.getWriter().write('\uFEFF');

        reportService.exportUsersToCsv(response.getWriter());
    }

    @GetMapping("/documents-by-category")
    public ResponseEntity<ApiResponse<List<CategoryDocumentCountDto>>> getDocumentCountByCategory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        List<CategoryDocumentCountDto> stats = reportService.getDocumentCountByCategory(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    @GetMapping("/export/documents-by-category")
    public void exportDocumentsByCategoryCsv(
            HttpServletResponse response,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate)
            throws IOException {

        response.setContentType("text/csv; charset=UTF-8");
        DateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
        String currentDateTime = dateFormatter.format(new Date());
        String headerValue = "attachment; filename=report_docs_by_category_" + currentDateTime + ".csv";
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, headerValue);

        response.getWriter().write('\uFEFF');

        List<CategoryDocumentCountDto> data = reportService.getDocumentCountByCategory(startDate, endDate);

        try (PrintWriter writer = response.getWriter()) {
            writer.println("Ten Danh Muc,So Luong Tai Lieu");
            for (CategoryDocumentCountDto item : data) {
                writer.println("\"" + item.getCategoryName() + "\"," + item.getDocumentCount());
            }
        }
    }
}
