package ru.kultishov.cookbook.category.dto;

import ru.kultishov.cookbook.category.Category;

public record CategoryResponse(Integer id, String name)
{
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
