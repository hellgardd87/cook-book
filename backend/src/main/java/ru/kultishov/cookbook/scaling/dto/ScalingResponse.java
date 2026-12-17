package ru.kultishov.cookbook.scaling.dto;

import ru.kultishov.cookbook.recipe.dto.RecipeResponse;

import java.math.BigDecimal;
import java.util.List;

public record ScalingResponse(
        Integer recipeId,
        BigDecimal factor,
        BigDecimal servings,
        int activeMinutes,
        int totalMinutes,
        List<RecipeResponse.Ingredient> ingredients
) {}
