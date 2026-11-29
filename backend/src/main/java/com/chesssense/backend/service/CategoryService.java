package com.chesssense.backend.service;

import com.chesssense.backend.dto.CategoryRequest;
import com.chesssense.backend.dto.CategoryResponse;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.ResourceNotFoundException;
import com.chesssense.backend.mapper.CategoryMapper;
import com.chesssense.backend.repository.CategoryRepository;
import com.chesssense.backend.repository.PositionRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categories;
    private final PositionRepository positions;

    public CategoryService(CategoryRepository categories, PositionRepository positions) {
        this.categories = categories;
        this.positions = positions;
    }

    public List<CategoryResponse> findAll() {
        return categories.findAll(Sort.by("name")).stream().map(CategoryMapper::toResponse).toList();
    }

    public CategoryResponse findById(Long id) {
        return CategoryMapper.toResponse(get(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A category named '" + name + "' already exists");
        }
        Category category = new Category();
        category.setName(name);
        category.setDescription(request.description());
        return CategoryMapper.toResponse(categories.save(category));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = get(id);
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A category named '" + name + "' already exists");
        }
        category.setName(name);
        category.setDescription(request.description());
        return CategoryMapper.toResponse(categories.save(category));
    }

    @Transactional
    public void delete(Long id) {
        Category category = get(id);
        if (positions.existsByCategoriesId(id)) {
            throw new ConflictException("Category is used by positions and cannot be deleted");
        }
        categories.delete(category);
    }

    private Category get(Long id) {
        return categories.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Category " + id + " not found"));
    }
}
