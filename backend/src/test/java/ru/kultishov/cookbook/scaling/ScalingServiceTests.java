package ru.kultishov.cookbook.scaling;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.kultishov.cookbook.recipe.RecipeService;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse.Ingredient;
import ru.kultishov.cookbook.scaling.dto.ScalingRequest;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScalingServiceTests {
    private final RecipeService recipes = mock(RecipeService.class);
    private final ScalingService service = new ScalingService(recipes);

    @Test
    void doesNotRoundRatioBeforeMultiplying() {
        var flour = new Ingredient(10, 1, "Мука", BigDecimal.valueOf(300), Unit.G, false);
        when(recipes.findById(1)).thenReturn(recipe(3, flour));

        var result = service.scale(1, new ScalingRequest(1, null, null, null));

        assertThat(result.factor()).isEqualByComparingTo("0.333333333333333");
        assertThat(result.servings()).isEqualByComparingTo("1");
        assertThat(result.ingredients().getFirst().amount()).isEqualByComparingTo("100");
    }

    @Test
    void usesIngredientIdEvenWhenProductOccursTwice() {
        var dough = new Ingredient(10, 1, "Мука", BigDecimal.valueOf(500), Unit.G, false);
        var topping = new Ingredient(11, 1, "Мука", BigDecimal.valueOf(100), Unit.G, false);
        when(recipes.findById(1)).thenReturn(recipe(3, dough, topping));

        var result = service.scale(1, new ScalingRequest(null, 11, new BigDecimal("0.05"), Unit.KG));

        assertThat(result.factor()).isEqualByComparingTo("0.5");
        assertThat(result.servings()).isEqualByComparingTo("1.5");
        assertThat(result.ingredients().getFirst().amount()).isEqualByComparingTo("250");
        assertThat(result.ingredients().getLast().amount()).isEqualByComparingTo("0.05");
        assertThat(result.ingredients().getLast().unit()).isEqualTo(Unit.KG);
    }

    @ParameterizedTest
    @CsvSource({"1, KG, 500, G", "1.5, L, 750, ML", "2000, G, 1, KG", "3000, ML, 1.5, L"})
    void choosesDisplayUnit(BigDecimal amount, Unit unit, BigDecimal expected, Unit expectedUnit) {
        var ingredient = new Ingredient(10, 1, "Продукт", amount, unit, false);
        when(recipes.findById(1)).thenReturn(recipe(2, ingredient));

        var result = service.scale(1, new ScalingRequest(1, null, null, null)).ingredients().getFirst();

        assertThat(result.amount()).isEqualByComparingTo(expected);
        assertThat(result.unit()).isEqualTo(expectedUnit);
    }

    private RecipeResponse recipe(int servings, Ingredient... ingredients) {
        return new RecipeResponse(1, "Рецепт", "Описание", servings, 10, 30, false, null, null,
                List.of(ingredients), List.of("Приготовить"), List.of(), List.of());
    }
}
