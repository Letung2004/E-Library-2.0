package com.example.elibrary.category.service;

import com.example.elibrary.category.dto.CategoryCreateUpdateRequest;
import com.example.elibrary.category.model.Category;
import com.example.elibrary.category.repository.CategoryRepository;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.document.repository.DocumentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private DocumentRepository documentRepository;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    @DisplayName("Tạo danh mục mới thành công khi tên chưa tồn tại")
    void create_UniqueName_SavesCategory() {
        CategoryCreateUpdateRequest request = new CategoryCreateUpdateRequest("Trí tuệ nhân tạo", "Tài liệu AI/ML");
        when(categoryRepository.findByCategoryName("Trí tuệ nhân tạo")).thenReturn(Optional.empty());
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> {
            Category c = inv.getArgument(0);
            c.setCategoryId(3);
            return c;
        });

        Category created = categoryService.create(request);

        assertEquals(3, created.getCategoryId());
        assertEquals("Trí tuệ nhân tạo", created.getCategoryName());
    }

    @Test
    @DisplayName("Chặn xóa danh mục đang chứa tài liệu và ném ResourceConflictException (409)")
    void delete_CategoryHasDocuments_ThrowsResourceConflictException() {
        Category category = Category.builder().categoryId(1).categoryName("CNTT").build();
        when(categoryRepository.findById(1)).thenReturn(Optional.of(category));
        when(documentRepository.existsByCategories_CategoryId(1)).thenReturn(true);

        assertThrows(ResourceConflictException.class, () -> categoryService.delete(1));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Cho phép xóa danh mục không gắn với tài liệu nào")
    void delete_CategoryWithoutDocuments_DeletesSuccessfully() {
        Category category = Category.builder().categoryId(2).categoryName("Danh mục trống").build();
        when(categoryRepository.findById(2)).thenReturn(Optional.of(category));
        when(documentRepository.existsByCategories_CategoryId(2)).thenReturn(false);

        categoryService.delete(2);

        verify(categoryRepository).delete(category);
    }
}
