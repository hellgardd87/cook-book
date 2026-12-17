package ru.kultishov.cookbook;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.recipe.RecipeService;
import ru.kultishov.cookbook.recipe.dto.RecipeRequest;
import ru.kultishov.cookbook.recipe.dto.RecipeRequest.Ingredient;
import ru.kultishov.cookbook.stock.StockService;
import ru.kultishov.cookbook.stock.dto.StockRequest;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class RecipeAvailabilityApiTests {
    private static final String URL = "/api/v1/recipes/{recipeId}/availability";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    RecipeService recipes;
    @Autowired
    StockService stocks;

    @Test
    void findsLimitingProductAndScalesShortageWithoutSpendingStock() throws Exception {
        int chicken = product("CHICKEN");
        int milk = product("MILK");
        int rice = product("RICE");
        int id = recipe(2, ingredient(chicken, "400", Unit.G), ingredient(milk, "200", Unit.ML),
                ingredient(rice, "200", Unit.G));
        stocks.replace(chicken, new StockRequest(BigDecimal.ONE, Unit.KG, false));
        stocks.replace(milk, new StockRequest(new BigDecimal("0.35"), Unit.L, false));
        stocks.replace(rice, new StockRequest(BigDecimal.valueOf(400), Unit.G, false));
        var before = stocks.findAll();

        mvc.perform(get(URL, id).param("servings", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servings").value(4))
                .andExpect(jsonPath("$.maxServings").value(3))
                .andExpect(jsonPath("$.ingredients[0].maxServings").value(5))
                .andExpect(jsonPath("$.ingredients[0].missing").value(0))
                .andExpect(jsonPath("$.ingredients[1].productId").value(milk))
                .andExpect(jsonPath("$.ingredients[1].required").value(400))
                .andExpect(jsonPath("$.ingredients[1].available").value(350))
                .andExpect(jsonPath("$.ingredients[1].missing").value(50))
                .andExpect(jsonPath("$.ingredients[1].maxServings").value(3))
                .andExpect(jsonPath("$.ingredients[2].missing").value(0));
        assertThat(stocks.findAll()).containsExactlyInAnyOrderElementsOf(before);
        assertThat(recipes.findById(id).servings()).isEqualTo(2);
    }

    @Test
    void combinesCompatibleRowsBeforeSubtractingStock() throws Exception {
        int flour = product("FLOUR");
        int id = recipe(2, ingredient(flour, "150", Unit.G), ingredient(flour, "0.5", Unit.KG));
        stocks.replace(flour, new StockRequest(BigDecimal.valueOf(300), Unit.G, false));

        mvc.perform(get(URL, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servings").value(2))
                .andExpect(jsonPath("$.maxServings").value(0))
                .andExpect(jsonPath("$.ingredients.length()").value(1))
                .andExpect(jsonPath("$.ingredients[0].unit").value("G"))
                .andExpect(jsonPath("$.ingredients[0].required").value(650))
                .andExpect(jsonPath("$.ingredients[0].missing").value(350));
    }

    @Test
    void ignoresIncompatibleAndAbsentStock() throws Exception {
        int egg = product("EGG");
        int id = recipe(3, ingredient(egg, "2", Unit.PCS), ingredient(egg, "100", Unit.G),
                ingredient(product("OIL"), "30", Unit.ML));
        stocks.replace(egg, new StockRequest(BigDecimal.valueOf(2), Unit.PCS, false));

        mvc.perform(get(URL, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxServings").value(0))
                .andExpect(jsonPath("$.ingredients[0].maxServings").value(3))
                .andExpect(jsonPath("$.ingredients[1].missing").value(100))
                .andExpect(jsonPath("$.ingredients[2].missing").value(30));
    }

    @Test
    void hasNoNumericLimitForStaplesAndIngredientsToTaste() throws Exception {
        int salt = product("SALT");
        int id = recipe(2, ingredient(salt, "5", Unit.G),
                new Ingredient(null, product("PEPPER"), null, null, true));
        stocks.replace(salt, new StockRequest(null, null, true));

        mvc.perform(get(URL, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxServings").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.ingredients.length()").value(1))
                .andExpect(jsonPath("$.ingredients[0].alwaysAtHome").value(true))
                .andExpect(jsonPath("$.ingredients[0].missing").value(0));
    }

    @Test
    void capsServingsAtLargestSupportedRequest() throws Exception {
        int rice = product("RICE");
        int id = recipe(4, ingredient(rice, "1", Unit.G));
        stocks.replace(rice, new StockRequest(BigDecimal.valueOf(999999999), Unit.G, false));

        mvc.perform(get(URL, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxServings").value(Integer.MAX_VALUE))
                .andExpect(jsonPath("$.ingredients[0].maxServings").value(Integer.MAX_VALUE));
    }

    @Test
    void validatesIdsAndPortions() throws Exception {
        mvc.perform(get(URL, 0)).andExpect(status().isBadRequest());
        mvc.perform(get(URL, 1).param("servings", "0")).andExpect(status().isBadRequest());
        mvc.perform(get(URL, 1).param("servings", "1.5")).andExpect(status().isBadRequest());
        mvc.perform(get(URL, Integer.MAX_VALUE)).andExpect(status().isNotFound());
    }

    private int product(String name) {
        return jdbc.sql("insert into products(name) values (?) returning id")
                .param(name).query(Integer.class).single();
    }

    private Ingredient ingredient(int product, String amount, Unit unit) {
        return new Ingredient(null, product, new BigDecimal(amount), unit, false);
    }

    private int recipe(int servings, Ingredient... ingredients) {
        return recipes.create(new RecipeRequest("Dinner", "Test", servings, 5, 10, false, null,
                List.of(ingredients), List.of("Cook"), Set.of(), Set.of())).id();
    }
}
