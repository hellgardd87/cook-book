package ru.kultishov.cookbook.recipe.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.util.StringUtils;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record RecipeRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank String description,
        @NotNull @Positive Integer servings,
        @NotNull @PositiveOrZero Integer activeMinutes,
        @NotNull @Positive Integer totalMinutes,
        Boolean freezable,
        String freezingNote,
        @NotEmpty List<@NotNull @Valid Ingredient> ingredients,
        @NotEmpty List<@NotBlank String> steps,
        Set<@NotNull @Positive Integer> categoryIds,
        Set<@NotNull @Positive Integer> equipmentIds
) {
    public RecipeRequest {
        title = title == null ? null : title.strip();
        description = description == null ? null : description.strip();
        freezable = Boolean.TRUE.equals(freezable);
        categoryIds = categoryIds == null ? Set.of() : categoryIds;
        equipmentIds = equipmentIds == null ? Set.of() : equipmentIds;
    }

    @JsonIgnore
    @AssertTrue(message = "Разрешите заморозку, чтобы добавить пояснение")
    public boolean isFreezingNoteAllowed() {
        return freezable || !StringUtils.hasText(freezingNote);
    }

    public record Ingredient(
            @Positive Integer id,
            @NotNull @Positive Integer productId,
            @Positive BigDecimal amount,
            Unit unit,
            Boolean toTaste
    ) {
        public Ingredient {
            toTaste = Boolean.TRUE.equals(toTaste);
        }
    }
}
