package com.example.elibrary.report.service;

import com.example.elibrary.category.repository.CategoryRepository;
import com.example.elibrary.common.exception.FileStorageException;
import com.example.elibrary.report.dto.CategoryDocumentCountDto;
import com.example.elibrary.report.dto.DashboardStatsDto;
import com.example.elibrary.document.repository.DocumentRepository;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.repository.UserRepository;
import com.opencsv.CSVWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.Writer;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {

    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    @Cacheable(value = "dashboardStats", key = "'dashboard_stats'")
    public DashboardStatsDto getDashboardStats() {
        log.info("Fetching dashboard statistics");
        long totalUsers = userRepository.count();
        long totalDocuments = documentRepository.count();
        long totalCategories = categoryRepository.count();

        return new DashboardStatsDto(totalUsers, totalDocuments, totalCategories);
    }

    @Transactional(readOnly = true)
    public void exportUsersToCsv(Writer writer) {
        log.info("Exporting users to CSV");

        try (CSVWriter csvWriter = new CSVWriter(writer)) {
            String[] header = { "ID", "Username", "Email", "Role", "Status", "Full Name" };
            csvWriter.writeNext(header);

            List<User> users = userRepository.findAll();
            for (User user : users) {
                String[] row = {
                        String.valueOf(user.getUserId()),
                        user.getUsername(),
                        user.getEmail(),
                        user.getRole().name(),
                        user.getStatus().name(),
                        user.getFullName() != null ? user.getFullName() : ""
                };
                csvWriter.writeNext(row);
            }

            log.info("Successfully exported {} users to CSV", users.size());
        } catch (IOException e) {
            log.error("Error exporting users to CSV", e);
            throw new FileStorageException("Không thể xuất file CSV", e);
        }
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "reports", key = "'category_document_count_' + #startDate + '_' + #endDate")
    public List<CategoryDocumentCountDto> getDocumentCountByCategory(LocalDateTime startDate, LocalDateTime endDate) {
        log.info("Fetching document count by category from {} to {}", startDate, endDate);
        return categoryRepository.countDocumentsByCategory(startDate, endDate);
    }
}
