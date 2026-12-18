package com.example.elibrary.category.mapper;

import com.example.elibrary.category.dto.CategoryDto;
import com.example.elibrary.category.model.Category;

public class CategoryMapper {
    public static CategoryDto toCategoryDto(Category category) {
        if (category == null)
            return null;
        CategoryDto dto = new CategoryDto();
        dto.setCategoryId(category.getCategoryId());
        dto.setCategoryName(category.getCategoryName());
        dto.setDescription(category.getDescription());
        return dto;
    }
}