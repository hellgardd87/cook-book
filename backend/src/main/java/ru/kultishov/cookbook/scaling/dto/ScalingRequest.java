package ru.kultishov.cookbook.scaling.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;

public record ScalingRequest(
        @Positive Integer servings,
        @Positive Integer ingredientId,
        @Positive @Digits(integer = 9, fraction = 6) BigDecimal amount,
        Unit unit
) {
    @AssertTrue(message = "Укажите либо число порций, либо ID ингредиента, количество и единицу измерения")
    public boolean isSelectionValid() {
        if (servings != null) {
            return ingredientId == null && amount == null && unit == null;
        }
        return ingredientId != null && amount != null && unit != null;
    }
}
