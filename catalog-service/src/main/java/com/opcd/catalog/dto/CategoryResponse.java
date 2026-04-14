package com.opcd.catalog.dto;

import com.opcd.catalog.entity.Category;

public record CategoryResponse(
        Long id,
        String name,
        String slug,
        String description,
        Long parentId
) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getParentId()
        );
    }
}
