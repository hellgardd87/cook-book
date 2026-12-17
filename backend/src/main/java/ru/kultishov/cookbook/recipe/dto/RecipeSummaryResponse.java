package ru.kultishov.cookbook.recipe.dto;

import ru.kultishov.cookbook.recipe.Recipe;

public record RecipeSummaryResponse(
        Integer id, String title, String description, int servings, int activeMinutes, int totalMinutes,
        boolean freezable, String photoUrl
) {
    public static RecipeSummaryResponse from(Recipe recipe, String photoUrl) {
        return new RecipeSummaryResponse(recipe.getId(), recipe.getTitle(), recipe.getDescription(),
                recipe.getServings(), recipe.getActiveMinutes(), recipe.getTotalMinutes(), recipe.isFreezable(), photoUrl);
    }
}
