package ru.kultishov.cookbook.recipe.photo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "recipe_photos")
public class RecipePhoto {
    @Id
    @Column(name = "recipe_id")
    private Integer recipeId;

    @Column(nullable = false, length = 32)
    private String contentType;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] data;

    protected RecipePhoto() {}

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }
}
