package com.example.elibrary.document.repository;

import com.example.elibrary.document.model.FavoriteDocument;
import com.example.elibrary.document.model.FavoriteDocumentId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FavoriteDocumentRepository extends JpaRepository<FavoriteDocument, FavoriteDocumentId> {

    List<FavoriteDocument> findByUser_UserId(Integer userId);

    @Query("SELECT DISTINCT f FROM FavoriteDocument f JOIN FETCH f.document d LEFT JOIN FETCH d.categories WHERE f.user.userId = :userId")
    List<FavoriteDocument> findByUserIdWithDocumentAndCategories(@Param("userId") Integer userId);

    Optional<FavoriteDocument> findByUser_UserIdAndDocument_DocumentId(Integer userId, Integer documentId);

    long countByDocument_DocumentId(Integer documentId);

    void deleteByDocument_DocumentId(Integer documentId);

    @Query("SELECT f.document.documentId, COUNT(f.document.documentId) " +
            "FROM FavoriteDocument f " +
            "WHERE f.document.documentId IN :documentIds " +
            "GROUP BY f.document.documentId")
    List<Object[]> countFavoritesByDocumentIds(@Param("documentIds") List<Integer> documentIds);
}
