package ru.kultishov.cookbook.recipe;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<Recipe, Integer>, JpaSpecificationExecutor<Recipe> {
    @EntityGraph(attributePaths = "ingredients.product")
    List<Recipe> findAllByIdIn(List<Integer> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select recipe from Recipe recipe where recipe.id = :id")
    Optional<Recipe> findByIdForUpdate(@Param("id") Integer id);
}
