package ru.kultishov.cookbook;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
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
import ru.kultishov.cookbook.recipe.dto.RecipeRequest.Ingredient;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.stock.StockService;
import ru.kultishov.cookbook.stock.dto.StockRequest;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class PlanApiTests {
    private static final String PLAN = "/api/v1/plan";
    @Autowired
    MockMvc mvc;
    @Autowired
    RecipeService recipes;
    @Autowired
    StockService stocks;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    EntityManager entityManager;

    @Test
    void keepsInsertionOrderWhenEditingAndMovesReaddedDishToEnd() throws Exception {
        int rice = product("RICE");
        var chicken = recipes.create(dish(ingredient(rice, "100", Unit.G)));
        var soup = recipes.create(dish(ingredient(rice, "50", Unit.G)));
        save(soup, 2);
        save(chicken, 3);
        reload();
        // CURRENT_TIMESTAMP одинаков для всех вставок в одной тестовой транзакции.
        jdbc.sql("update cooking_plan set created_at = current_timestamp - interval '2 minutes' where recipe_id = ?")
                .param(soup.id()).update();
        jdbc.sql("update cooking_plan set created_at = current_timestamp - interval '1 minute' where recipe_id = ?")
                .param(chicken.id()).update();
        save(soup, 4);
        reload();
        mvc.perform(get(PLAN)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dishes[0].recipeId").value(soup.id()))
                .andExpect(jsonPath("$.dishes[0].servings").value(4))
                .andExpect(jsonPath("$.dishes[1].recipeId").value(chicken.id()));

        mvc.perform(delete(PLAN + "/{id}", soup.id())).andExpect(status().isNoContent());
        reload();
        save(soup, 1);
        reload();
        mvc.perform(get(PLAN)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dishes[0].recipeId").value(chicken.id()))
                .andExpect(jsonPath("$.dishes[1].recipeId").value(soup.id()));
    }

    @Test
    void combinesDishesAndSubtractsStockOnlyOnce() throws Exception {
        int chicken = product("CHICKEN");
        var soup = recipes.create(dish(ingredient(chicken, "500", Unit.G)));
        var roast = recipes.create(dish(ingredient(chicken, "0.5", Unit.KG)));
        stocks.replace(chicken, new StockRequest(BigDecimal.valueOf(400), Unit.G, false));
        save(soup, 2);
        save(roast, 4);
        reload();
        mvc.perform(get(PLAN)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dishes.length()").value(2))
                .andExpect(jsonPath("$.products.length()").value(1))
                .andExpect(jsonPath("$.products[0].unit").value("KG"))
                .andExpect(jsonPath("$.products[0].required").value(1.5))
                .andExpect(jsonPath("$.products[0].available").value(0.4))
                .andExpect(jsonPath("$.products[0].missing").value(1.1));
        assertThat(stocks.findAll().getFirst().amount()).isEqualByComparingTo("400");
    }

    @Test
    void replacesPortionsAndRemovesDishWithoutDeletingRecipe() throws Exception {
        var recipe = recipes.create(dish(ingredient(product("EGG"), "1", Unit.PCS)));
        save(recipe, 4);
        save(recipe, 1);
        reload();
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.dishes.length()").value(1))
                .andExpect(jsonPath("$.products[0].missing").value(0.5));
        mvc.perform(delete(PLAN + "/{id}", recipe.id())).andExpect(status().isNoContent());
        reload();
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.dishes").isEmpty()).andExpect(jsonPath("$.products").isEmpty());
        assertThat(recipes.findById(recipe.id()).servings()).isEqualTo(2);
    }

    @Test
    void scalesByIngredientAndUsesLatestRecipe() throws Exception {
        int milk = product("MILK");
        var recipe = recipes.create(dish(ingredient(milk, "400", Unit.ML)));
        replace(recipe.id(), """
                {"ingredientId":%d,"amount":0.3,"unit":"L"}
                """.formatted(recipe.ingredients().getFirst().id())).andExpect(status().isNoContent());
        reload();
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.dishes[0].servings").value(1.5))
                .andExpect(jsonPath("$.products[0].missing").value(300));
        recipes.update(recipe.id(), dish(ingredient(milk, "200", Unit.ML)));
        reload();
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.products[0].required").value(150));
        recipes.delete(recipe.id());
        reload();
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.dishes").isEmpty());
    }

    @Test
    void keepsRequestedQuantityWhenServingsAreRepeatingDecimals() throws Exception {
        var recipe = recipes.create(dish(ingredient(product("RICE"), "300", Unit.G)));
        replace(recipe.id(), """
                {"ingredientId":%d,"amount":100,"unit":"G"}
                """.formatted(recipe.ingredients().getFirst().id())).andExpect(status().isNoContent());
        reload();
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.products[0].required").value(100));
    }

    @Test
    void keepsIncompatibleUnitsAndToTasteSeparate() throws Exception {
        int egg = product("EGG");
        var recipe = recipes.create(dish(ingredient(egg, "1", Unit.PCS), ingredient(egg, "100", Unit.G),
                new Ingredient(null, egg, null, null, true)));
        stocks.replace(egg, new StockRequest(BigDecimal.TEN, Unit.PCS, false));
        save(recipe, 2);
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.products.length()").value(3))
                .andExpect(jsonPath("$.products[0].missing").value(0))
                .andExpect(jsonPath("$.products[1].missing").value(100))
                .andExpect(jsonPath("$.products[2].toTaste").value(true))
                .andExpect(jsonPath("$.products[2].required").doesNotExist());
    }

    @Test
    void returnsStapleForOneCalculationOnly() throws Exception {
        int salt = product("SALT");
        stocks.replace(salt, new StockRequest(BigDecimal.ONE, Unit.G, true));
        save(recipes.create(dish(ingredient(salt, "3", Unit.G))), 2);
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.products[0].excluded").value(true))
                .andExpect(jsonPath("$.products[0].missing").value(0));
        mvc.perform(get(PLAN).param("includeProductIds", String.valueOf(salt)))
                .andExpect(jsonPath("$.products[0].excluded").value(false))
                .andExpect(jsonPath("$.products[0].missing").value(2));
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.products[0].excluded").value(true));
        assertThat(stocks.findAll().getFirst().alwaysAtHome()).isTrue();
    }

    @Test
    void rejectsInvalidPlanEntries() throws Exception {
        replace(0, "{\"servings\":1}").andExpect(status().isBadRequest());
        replace(1, "{\"servings\":0}").andExpect(status().isBadRequest());
        replace(1, "{}").andExpect(status().isBadRequest());
        replace(Integer.MAX_VALUE, "{\"servings\":2}").andExpect(status().isNotFound());
        mvc.perform(get(PLAN)).andExpect(jsonPath("$.dishes").isEmpty());
    }

    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private ResultActions replace(int id, String body) throws Exception {
        return mvc.perform(put(PLAN + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void save(RecipeResponse recipe, int servings) throws Exception {
        replace(recipe.id(), "{\"servings\":" + servings + "}").andExpect(status().isNoContent());
    }

    private int product(String name) {
        return jdbc.sql("insert into products(name) values (?) returning id").param(name).query(Integer.class).single();
    }

    private Ingredient ingredient(int product, String amount, Unit unit) {
        return new Ingredient(null, product, new BigDecimal(amount), unit, false);
    }

    private RecipeRequest dish(Ingredient... ingredients) {
        return new RecipeRequest("Dinner", "Test", 2, 5, 10, false, null, List.of(ingredients),
                List.of("Cook"), Set.of(), Set.of());
    }
}
