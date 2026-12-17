package ru.kultishov.cookbook.recipe.dto;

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
