package com.opcd.catalog.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateCategoryRequest(
        @NotBlank(message = "Name is required") String name,
        @NotBlank(message = "Slug is required") String slug,
        String description,
        Long parentId
) {}
