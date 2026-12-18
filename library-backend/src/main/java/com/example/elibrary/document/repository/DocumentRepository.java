package com.example.elibrary.document.repository;

import com.example.elibrary.document.model.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Integer> {

    Page<Document> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    @Query(value = "SELECT DISTINCT d FROM Document d LEFT JOIN FETCH d.categories",
            countQuery = "SELECT count(DISTINCT d) FROM Document d")
    Page<Document> findAllWithCategories(Pageable pageable);

    @Query(value = "SELECT DISTINCT d FROM Document d LEFT JOIN FETCH d.categories WHERE lower(d.title) LIKE lower(concat('%', :title, '%'))",
            countQuery = "SELECT count(DISTINCT d) FROM Document d WHERE lower(d.title) LIKE lower(concat('%', :title, '%'))")
    Page<Document> findByTitleContainingIgnoreCaseWithCategories(@Param("title") String title, Pageable pageable);

    @Query("SELECT d FROM Document d LEFT JOIN FETCH d.categories WHERE d.documentId = :id")
    Optional<Document> findByIdWithCategories(@Param("id") Integer id);

    boolean existsByCategories_CategoryId(Integer categoryId);
}
