package ru.kultishov.cookbook.plan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "cooking_plan")
class PlanEntry {
    @Id
    @Column(name = "recipe_id")
    private Integer recipeId;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "servings")
    private BigDecimal servings;

    protected PlanEntry() {}

    PlanEntry(Integer recipeId, BigDecimal servings) {
        this.recipeId = recipeId;
        this.servings = servings;
    }

    Integer getRecipeId() {
        return recipeId;
    }

    BigDecimal getServings() {
        return servings;
    }
}
