package com.example.elibrary.category.service;

import com.example.elibrary.category.dto.CategoryCreateUpdateRequest;
import com.example.elibrary.category.model.Category;
import com.example.elibrary.category.repository.CategoryRepository;
import com.example.elibrary.common.exception.ResourceConflictException;
import com.example.elibrary.common.exception.ResourceNotFoundException;
import com.example.elibrary.document.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final DocumentRepository documentRepository;

    @Transactional(readOnly = true)
    @Cacheable(value = "categories", key = "'all_categories'")
    public List<Category> findAll() {
        log.info("Fetching all categories");
        return categoryRepository.findAll();
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "categories", key = "'categories_page_' + #pageable.pageNumber + '_' + #pageable.pageSize")
    public Page<Category> findAll(Pageable pageable) {
        log.info("Fetching categories with pagination");
        return categoryRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "categories", key = "#id")
    public Category findById(Integer id) {
        log.debug("Finding category by ID: {}", id);
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục với ID: " + id));
    }

    @Transactional(readOnly = true)
    public Category findByName(String categoryName) {
        log.debug("Finding category by name: {}", categoryName);
        return categoryRepository.findByCategoryName(categoryName)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục: " + categoryName));
    }

    @Transactional
    @CacheEvict(value = { "categories", "dashboardStats", "reports" }, allEntries = true)
    public Category create(CategoryCreateUpdateRequest request) {
        log.info("Creating new category: {}", request.getCategoryName());

        if (categoryRepository.findByCategoryName(request.getCategoryName()).isPresent()) {
            throw new ResourceConflictException("Danh mục '" + request.getCategoryName() + "' đã tồn tại");
        }

        Category category = Category.builder()
                .categoryName(request.getCategoryName())
                .description(request.getDescription())
                .build();

        Category savedCategory = categoryRepository.save(category);
        log.info("Category created successfully: {}", savedCategory.getCategoryName());
        return savedCategory;
    }

    @Transactional
    @CacheEvict(value = { "categories", "documents", "reports" }, allEntries = true)
    public Category update(Integer id, CategoryCreateUpdateRequest request) {
        log.info("Updating category: {}", id);

        Category category = findById(id);

        if (!category.getCategoryName().equals(request.getCategoryName()) &&
                categoryRepository.findByCategoryName(request.getCategoryName()).isPresent()) {
            throw new ResourceConflictException("Danh mục '" + request.getCategoryName() + "' đã tồn tại");
        }

        category.setCategoryName(request.getCategoryName());
        category.setDescription(request.getDescription());

        Category updatedCategory = categoryRepository.save(category);
        log.info("Category updated successfully: {}", updatedCategory.getCategoryName());
        return updatedCategory;
    }

    @Transactional
    @CacheEvict(value = { "categories", "dashboardStats", "reports" }, allEntries = true)
    public void delete(Integer id) {
        log.info("Deleting category: {}", id);

        Category category = findById(id);

        if (hasDocuments(category)) {
            throw new ResourceConflictException("Không thể xóa danh mục đang chứa tài liệu");
        }

        categoryRepository.delete(category);
        log.info("Category deleted successfully: {}", id);
    }

    @Transactional(readOnly = true)
    public long countCategories() {
        return categoryRepository.count();
    }

    @Transactional(readOnly = true)
    public boolean existsByName(String categoryName) {
        return categoryRepository.findByCategoryName(categoryName).isPresent();
    }

    public boolean hasDocuments(Category category) {
        if (category == null || category.getCategoryId() == null) {
            return false;
        }
        return documentRepository.existsByCategories_CategoryId(category.getCategoryId());
    }
}
