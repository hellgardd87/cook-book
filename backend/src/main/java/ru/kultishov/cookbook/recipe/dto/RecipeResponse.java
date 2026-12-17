package ru.kultishov.cookbook.recipe.dto;

import ru.kultishov.cookbook.category.dto.CategoryResponse;
import ru.kultishov.cookbook.equipment.dto.EquipmentResponse;
import ru.kultishov.cookbook.recipe.Recipe;
import ru.kultishov.cookbook.recipe.RecipeIngredient;
import ru.kultishov.cookbook.recipe.RecipeStep;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

public record RecipeResponse(
        Integer id,
        String title,
        String description,
        int servings,
        int activeMinutes,
        int totalMinutes,
        boolean freezable,
        String freezingNote,
        String photoUrl,
        List<Ingredient> ingredients,
        List<String> steps,
        List<CategoryResponse> categories,
        List<EquipmentResponse> equipment
) {
    public static RecipeResponse from(Recipe recipe, String photoUrl) {
        return new RecipeResponse(
                recipe.getId(), recipe.getTitle(), recipe.getDescription(), recipe.getServings(),
                recipe.getActiveMinutes(), recipe.getTotalMinutes(), recipe.isFreezable(), recipe.getFreezingNote(),
                photoUrl,
                recipe.getIngredients().stream().map(Ingredient::from).toList(),
                recipe.getSteps().stream().map(RecipeStep::getInstruction).toList(),
                recipe.getCategories().stream().map(CategoryResponse::from)
                        .sorted(Comparator.comparing(CategoryResponse::id)).toList(),
                recipe.getEquipment().stream().map(EquipmentResponse::from)
                        .sorted(Comparator.comparing(EquipmentResponse::id)).toList()
        );
    }

    public record Ingredient(Integer id, Integer productId, String productName, BigDecimal amount, Unit unit,
                             boolean toTaste) {
        private static Ingredient from(RecipeIngredient ingredient) {
            return new Ingredient(ingredient.getId(), ingredient.getProduct().getId(),
                    ingredient.getProduct().getName(), ingredient.getAmount(), ingredient.getUnit(),
                    ingredient.isToTaste());
        }
    }
}
