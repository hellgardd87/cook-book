package ru.kultishov.cookbook.recipe.exception;

public class InvalidRecipePhotoException extends RecipeValidationException {
    public InvalidRecipePhotoException(String message) {
        super("photo", message);
    }
}
