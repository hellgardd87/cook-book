package ru.kultishov.cookbook.plan;

import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;

public record PlanResponse(List<Dish> dishes, List<ProductTotal> products) {
    // Блюда, которые пользователь запланировал приготовить
    public record Dish(Integer recipeId, String title, BigDecimal servings) {}

    // Суммарная потребность в продуктах для всех этих блюд с учётом домашних запасов
    public record ProductTotal(Integer productId, String productName, Unit unit, BigDecimal required,
                               BigDecimal available, BigDecimal missing, boolean toTaste,
                               boolean alwaysAtHome, boolean excluded) {}
}
