package com.example.elibrary.category.repository;

import com.example.elibrary.category.model.Category;
import com.example.elibrary.report.dto.CategoryDocumentCountDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository để truy cập dữ liệu danh mục (Category).
 */
@Repository
public interface CategoryRepository extends JpaRepository<Category, Integer> {

    /**
     * Sửa lại query để có thêm bộ lọc thời gian.
     * 
     * @param startDate Ngày bắt đầu (có thể null)
     * @param endDate   Ngày kết thúc (có thể null)
     * @return Danh sách thống kê
     */
    @Query("SELECT new com.example.elibrary.report.dto.CategoryDocumentCountDto(c.categoryName, COUNT(d.id)) " +
            "FROM Category c LEFT JOIN c.documents d " +
            // Thêm điều kiện WHERE, chỉ áp dụng nếu startDate và endDate không null
            "WHERE (:startDate IS NULL OR d.createdAt >= :startDate) " +
            "AND (:endDate IS NULL OR d.createdAt <= :endDate) " +
            "GROUP BY c.categoryName " +
            "ORDER BY COUNT(d.id) DESC")
    List<CategoryDocumentCountDto> countDocumentsByCategory(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    Optional<Category> findByCategoryName(String categoryName);
}