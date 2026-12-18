package com.example.elibrary.report.repository;

import com.example.elibrary.report.model.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository để truy cập dữ liệu báo cáo (Report).
 */
@Repository
public interface ReportRepository extends JpaRepository<Report, Integer> {

    /**
     * Tìm các báo cáo theo loại.
     * 
     * @param reportType Loại báo cáo
     * @return Danh sách các báo cáo tìm thấy
     */
    List<Report> findByReportType(String reportType);
}