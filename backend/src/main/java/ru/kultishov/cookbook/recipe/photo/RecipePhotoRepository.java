package ru.kultishov.cookbook.recipe.photo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Set;

public interface RecipePhotoRepository extends JpaRepository<RecipePhoto, Integer> {
    @Query("select photo.recipeId from RecipePhoto photo where photo.recipeId in :recipeIds")
    Set<Integer> findRecipeIdsWithPhoto(@Param("recipeIds") Collection<Integer> recipeIds);

    @Modifying
    @Query(value = """
            INSERT INTO recipe_photos (recipe_id, content_type, data) VALUES (:recipeId, :contentType, :data)
            ON CONFLICT (recipe_id) DO UPDATE SET content_type = EXCLUDED.content_type, data = EXCLUDED.data
            """, nativeQuery = true)
    void upsert(@Param("recipeId") Integer recipeId, @Param("contentType") String contentType,
                @Param("data") byte[] data);

    @Modifying
    @Query("delete from RecipePhoto photo where photo.recipeId = :recipeId")
    void deleteForRecipe(@Param("recipeId") Integer recipeId);
}
