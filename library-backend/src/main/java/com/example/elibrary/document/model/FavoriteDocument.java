package com.example.elibrary.document.model;

import com.example.elibrary.user.model.User;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Entity này đại diện cho một bản ghi "yêu thích",
 * kết nối một User với một Document.
 */
@Data
@Entity
@Table(name = "favorite_documents")
@IdClass(FavoriteDocumentId.class) // Chỉ định lớp khóa chính kết hợp
public class FavoriteDocument {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id")
    private Document document;

    @CreationTimestamp
    @Column(name = "favorited_at", nullable = false, updatable = false)
    private LocalDateTime favoritedAt;
}