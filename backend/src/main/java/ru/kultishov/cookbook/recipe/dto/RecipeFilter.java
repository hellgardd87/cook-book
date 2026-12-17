package ru.kultishov.cookbook.recipe.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record RecipeFilter(
        String q,
        List<@NotNull @Positive Integer> categoryIds,
        List<@NotNull @Positive Integer> equipmentIds,
        @Positive Integer maxTotalMinutes,
        Boolean freezable
) {
    public RecipeFilter {
        q = q == null ? "" : q.strip();
        categoryIds = categoryIds == null ? List.of() : categoryIds;
        equipmentIds = equipmentIds == null ? List.of() : equipmentIds;
    }
}
