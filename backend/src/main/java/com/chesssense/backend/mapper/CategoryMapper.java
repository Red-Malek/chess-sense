package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.CategoryResponse;
import com.chesssense.backend.entity.Category;

public final class CategoryMapper {

    private CategoryMapper() {
    }

    public static CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription());
    }
}
