package ru.kultishov.cookbook.recipe.dto;

import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;

public record AvailabilityResponse(
        Integer recipeId,
        int servings,
        Integer maxServings,
        List<Item> ingredients
) {
    public record Item(Integer productId, String productName, Unit unit, BigDecimal required,
                       BigDecimal available, BigDecimal missing, boolean alwaysAtHome, Integer maxServings) {}
}
