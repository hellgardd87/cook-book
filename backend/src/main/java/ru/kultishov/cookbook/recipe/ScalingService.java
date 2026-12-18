package ru.kultishov.cookbook.recipe;

import org.springframework.stereotype.Service;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse.Ingredient;
import ru.kultishov.cookbook.recipe.exception.RecipeValidationException;
import ru.kultishov.cookbook.recipe.dto.ScalingRequest;
import ru.kultishov.cookbook.recipe.dto.ScalingResponse;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

@Service
public class ScalingService {
    private final RecipeService recipeService;

    public ScalingService(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    public ScalingResponse scale(Integer recipeId, ScalingRequest request) {
        RecipeResponse recipe = recipeService.findById(recipeId);
        Ratio ratio = calculateRatio(recipe, request);
        var ingredients = recipe.ingredients().stream()
                .map(ingredient -> scaleIngredient(ingredient, ratio, request))
                .toList();
        return new ScalingResponse(recipe.id(), ratio.apply(BigDecimal.ONE),
                ratio.apply(BigDecimal.valueOf(recipe.servings())), recipe.activeMinutes(),
                recipe.totalMinutes(), ingredients);
    }

    public BigDecimal calculateServings(Integer recipeId, ScalingRequest request) {
        RecipeResponse recipe = recipeService.findById(recipeId);
        Ratio ratio = calculateRatio(recipe, request);
        // План повторно использует порции при расчёте покупок, поэтому сохраняем запас точности.
        return BigDecimal.valueOf(recipe.servings()).multiply(ratio.target())
                .divide(ratio.original(), MathContext.DECIMAL128);
    }

    private Ratio calculateRatio(RecipeResponse recipe, ScalingRequest request) {
        if (request.servings() != null) {
            return new Ratio(BigDecimal.valueOf(request.servings()), BigDecimal.valueOf(recipe.servings()));
        }

        Ingredient selected = recipe.ingredients().stream()
                .filter(ingredient -> ingredient.id().equals(request.ingredientId()))
                .findFirst()
                .orElseThrow(() -> new RecipeValidationException("ingredientId", "В рецепте нет такого ингредиента"));
        if (selected.toTaste()) {
            throw new RecipeValidationException("ingredientId", "Нельзя пересчитать рецепт по ингредиенту «по вкусу»");
        }
        if (!selected.unit().isCompatibleWith(request.unit())) {
            throw new RecipeValidationException("unit", "Несовместимые единицы измерения");
        }
        BigDecimal target = request.unit().convertTo(request.amount(), selected.unit());
        return new Ratio(target, selected.amount());
    }

    private Ingredient scaleIngredient(Ingredient ingredient, Ratio ratio, ScalingRequest request) {
        if (ingredient.toTaste()) {
            return ingredient;
        }
        BigDecimal amount = ratio.apply(ingredient.amount());
        Unit unit = ingredient.id().equals(request.ingredientId())
                ? request.unit() : ingredient.unit().displayUnit(amount);
        return new Ingredient(ingredient.id(), ingredient.productId(), ingredient.productName(),
                ingredient.unit().convertTo(amount, unit), unit, false);
    }

    private record Ratio(BigDecimal target, BigDecimal original) {
        private static final MathContext PRECISION = new MathContext(15, RoundingMode.HALF_UP);

        // Умножаем до деления, чтобы не округлять коэффициент вроде 1/3 на промежуточном шаге
        BigDecimal apply(BigDecimal value) {
            return value.multiply(target).divide(original, PRECISION);
        }
    }
}
