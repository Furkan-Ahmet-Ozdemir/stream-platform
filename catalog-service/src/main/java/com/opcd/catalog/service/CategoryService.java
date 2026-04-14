package com.opcd.catalog.service;

import com.opcd.catalog.dto.CategoryResponse;
import com.opcd.catalog.dto.CreateCategoryRequest;
import com.opcd.catalog.entity.Category;
import com.opcd.catalog.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        var category = new Category();
        category.setName(request.name());
        category.setSlug(request.slug());
        category.setDescription(request.description());
        category.setParentId(request.parentId());
        return CategoryResponse.from(categoryRepository.save(category));
    }

    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAll().stream()
                .map(CategoryResponse::from)
                .toList();
    }
}
