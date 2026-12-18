package com.example.elibrary.document.dto;

import com.example.elibrary.category.dto.CategoryDto;
import lombok.Data;
import java.util.Set;

@Data
public class DocumentDto {
    private Integer documentId;
    private String title;
    private String author;
    private Integer publishYear;
    private String description;
    // Chúng ta không trả về đường dẫn file trực tiếp, mà sẽ tạo một URL để client
    // gọi
    private String fileUrl; // Ví dụ: /api/documents/download/{documentId}
    private String coverImageUrl; // Ví dụ: /api/documents/cover/{documentId}
    private Set<CategoryDto> categories;
    private long favoriteCount; // Thống kê số lượt yêu thích
}