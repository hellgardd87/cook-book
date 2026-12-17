package ru.kultishov.cookbook.recipe.exception;

public class RecipeValidationException extends RuntimeException {
    private final String field;

    public RecipeValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
