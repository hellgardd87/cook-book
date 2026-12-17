package ru.kultishov.cookbook.recipe.exception;

public class RecipeNotFoundException extends RuntimeException {
    public RecipeNotFoundException(Integer id) {
        super("Рецепт с ID " + id + " не найден");
    }
}
