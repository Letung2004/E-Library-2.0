package com.example.elibrary.document.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FavoriteDocumentId implements Serializable {
    private Integer user; // Tên thuộc tính phải khớp với tên trong Entity FavoriteDocument
    private Integer document; // Tên thuộc tính phải khớp với tên trong Entity FavoriteDocument
}