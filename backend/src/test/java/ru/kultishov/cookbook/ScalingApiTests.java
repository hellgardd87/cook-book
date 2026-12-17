package ru.kultishov.cookbook;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.recipe.RecipeService;
import ru.kultishov.cookbook.recipe.dto.RecipeRequest;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ScalingApiTests {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    RecipeService recipeService;
    @Autowired
    EntityManager entityManager;

    private RecipeResponse recipe;

    @BeforeEach
    void createRecipe() {
        int category = jdbc.sql("insert into categories(name) values ('DINNER') returning id")
                .query(Integer.class).single();
        var ingredients = List.of(
                new RecipeRequest.Ingredient(null, product("CHICKEN"), BigDecimal.valueOf(400), Unit.G, false),
                new RecipeRequest.Ingredient(null, product("CREAM"), BigDecimal.valueOf(200), Unit.ML, false),
                new RecipeRequest.Ingredient(null, product("ONION"), BigDecimal.ONE, Unit.PCS, false),
                new RecipeRequest.Ingredient(null, product("SALT"), null, null, true));
        recipe = recipeService.create(new RecipeRequest("Курица", "Со сливками", 4, 10, 30, false, null,
                ingredients, List.of("Приготовить"), Set.of(category), Set.of()));
        entityManager.clear();
    }

    @Test
    void scalesByIngredientWithoutChangingRecipe() throws Exception {
        int chicken = recipe.ingredients().getFirst().id();
        scale(recipe.id(), """
                {"ingredientId":%d,"amount":2,"unit":"KG"}
                """.formatted(chicken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipeId").value(recipe.id()))
                .andExpect(jsonPath("$.factor").value(5))
                .andExpect(jsonPath("$.servings").value(20))
                .andExpect(jsonPath("$.activeMinutes").value(10))
                .andExpect(jsonPath("$.totalMinutes").value(30))
                .andExpect(jsonPath("$.ingredients[0].id").value(chicken))
                .andExpect(jsonPath("$.ingredients[0].amount").value(2))
                .andExpect(jsonPath("$.ingredients[0].unit").value("KG"))
                .andExpect(jsonPath("$.ingredients[1].amount").value(1))
                .andExpect(jsonPath("$.ingredients[1].unit").value("L"))
                .andExpect(jsonPath("$.ingredients[2].amount").value(5))
                .andExpect(jsonPath("$.ingredients[2].unit").value("PCS"))
                .andExpect(jsonPath("$.ingredients[3].toTaste").value(true))
                .andExpect(jsonPath("$.ingredients[3].amount").value((Object) null))
                .andExpect(jsonPath("$.ingredients[3].unit").value((Object) null));
        entityManager.flush();
        entityManager.clear();
        assertThat(recipeService.findById(recipe.id())).isEqualTo(recipe);
    }

    @Test
    void scalesByServingsWithoutRoundingPiecesToIntegers() throws Exception {
        scale(recipe.id(), "{\"servings\":2}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.factor").value(0.5))
                .andExpect(jsonPath("$.servings").value(2))
                .andExpect(jsonPath("$.ingredients[0].amount").value(200))
                .andExpect(jsonPath("$.ingredients[2].amount").value(0.5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"servings\":0}", "{\"servings\":2,\"amount\":1}", "{\"ingredientId\":1}"})
    void rejectsInvalidSelections(String body) throws Exception {
        scale(recipe.id(), body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors").isNotEmpty());
    }

    @Test
    void rejectsIncompatibleUnitsAndUnavailableIngredients() throws Exception {
        String body = """
                {"ingredientId":%d,"amount":1,"unit":"L"}
                """;
        scale(recipe.id(), body.formatted(recipe.ingredients().getFirst().id()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("unit"));
        scale(recipe.id(), body.formatted(recipe.ingredients().getLast().id()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("ingredientId"));
        scale(recipe.id(), body.formatted(Integer.MAX_VALUE))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("ingredientId"));
    }

    @Test
    void rejectsInvalidRecipeIdsAndMalformedJson() throws Exception {
        scale(Integer.MAX_VALUE, "{\"servings\":2}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPE_NOT_FOUND"));
        scale(recipe.id(), "{").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        scale(recipe.id(), "{\"servings\":1.5}").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveRecipeIds(int id) throws Exception {
        scale(id, "{\"servings\":2}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("recipeId"))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
    }

    @Test
    void reportsInvalidServingCount() throws Exception {
        scale(recipe.id(), "{\"servings\":0}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("servings"));
    }

    private int product(String name) {
        return jdbc.sql("insert into products(name) values (?) returning id")
                .param(name).query(Integer.class).single();
    }

    private ResultActions scale(int recipeId, String body) throws Exception {
        return mvc.perform(post("/api/v1/recipes/{recipeId}/scale", recipeId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
