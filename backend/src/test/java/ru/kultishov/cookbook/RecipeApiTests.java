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
import ru.kultishov.cookbook.recipe.dto.RecipeRequest;
import ru.kultishov.cookbook.unit.Unit;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class RecipeApiTests {
    private static final String URL = "/api/v1/recipes";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EntityManager entityManager;

    private int chicken;
    private int salt;
    private int soup;
    private int dinner;
    private int pan;
    private int oven;

    @BeforeEach
    void addReferences() {
        chicken = jdbc.sql("insert into products(name) values ('CHICKEN') returning id").query(Integer.class).single();
        salt = jdbc.sql("insert into products(name) values ('SALT') returning id").query(Integer.class).single();
        soup = jdbc.sql("insert into categories(name) values ('SOUP') returning id").query(Integer.class).single();
        dinner = jdbc.sql("insert into categories(name) values ('DINNER') returning id").query(Integer.class).single();
        pan = jdbc.sql("insert into equipment(name) values ('PAN') returning id").query(Integer.class).single();
        oven = jdbc.sql("insert into equipment(name) values ('OVEN') returning id").query(Integer.class).single();
    }

    @Test
    void createsReadsUpdatesAndDeletesARecipe() throws Exception {
        var created = create(request(" Chicken soup ", 25, true, Set.of(soup), Set.of(pan)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Chicken soup"))
                .andExpect(jsonPath("$.ingredients[0].productId").value(chicken))
                .andExpect(jsonPath("$.ingredients[0].amount").value(0.125))
                .andExpect(jsonPath("$.ingredients[1].toTaste").value(true))
                .andExpect(jsonPath("$.ingredients[1].amount").hasJsonPath())
                .andExpect(jsonPath("$.ingredients[1].amount").value((Object) null))
                .andExpect(jsonPath("$.steps[0]").value("Cook"))
                .andExpect(jsonPath("$.steps[1]").value("Serve"))
                .andExpect(jsonPath("$.categories[0].id").value(soup))
                .andExpect(jsonPath("$.equipment[0].id").value(pan))
                .andReturn().getResponse();
        var body = JSON.readTree(created.getContentAsString());
        int recipeId = body.get("id").asInt();
        int ingredientId = body.get("ingredients").get(0).get("id").asInt();
        assertThat(created.getHeader("Location")).endsWith(URL + "/" + recipeId);

        entityManager.clear();
        mvc.perform(get(URL + "/{id}", recipeId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients[0].id").value(ingredientId))
                .andExpect(jsonPath("$.steps[1]").value("Serve"));

        var updated = new RecipeRequest("Chicken stew", "New description", 4, 10, 40, false, null,
                List.of(new RecipeRequest.Ingredient(ingredientId, chicken, new BigDecimal("0.250"), Unit.KG, false)),
                List.of("Simmer"), Set.of(dinner), Set.of(oven));
        mvc.perform(put(URL + "/{id}", recipeId).contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients.length()").value(1))
                .andExpect(jsonPath("$.ingredients[0].id").value(ingredientId));

        entityManager.clear();
        mvc.perform(get(URL + "/{id}", recipeId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Chicken stew"))
                .andExpect(jsonPath("$.ingredients[0].amount").value(0.25))
                .andExpect(jsonPath("$.steps.length()").value(1))
                .andExpect(jsonPath("$.steps[0]").value("Simmer"))
                .andExpect(jsonPath("$.categories[0].id").value(dinner))
                .andExpect(jsonPath("$.equipment[0].id").value(oven));

        mvc.perform(delete(URL + "/{id}", recipeId)).andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get(URL + "/{id}", recipeId)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPE_NOT_FOUND"))
                .andExpect(jsonPath("$.errors").isEmpty());
        assertThat(jdbc.sql("select count(*) from recipe_ingredients where recipe_id = :id")
                .param("id", recipeId).query(Long.class).single()).isZero();
        assertThat(jdbc.sql("select count(*) from products where id in (:chicken, :salt)")
                .param("chicken", chicken).param("salt", salt).query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void leavesRecipeIntactWhenUpdateReferencesAnUnknownCategory() throws Exception {
        var created = create(request("Soup", 25, false, Set.of(soup), Set.of(pan)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        var original = JSON.readTree(created.getContentAsString());
        int recipeId = original.get("id").asInt();
        int ingredientId = original.get("ingredients").get(0).get("id").asInt();

        var rejected = request("Changed title", 30, true, Set.of(Integer.MAX_VALUE), Set.of(oven));
        mvc.perform(put(URL + "/{id}", recipeId).contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(rejected)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("categoryIds"));

        entityManager.clear();
        mvc.perform(get(URL + "/{id}", recipeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Soup"))
                .andExpect(jsonPath("$.totalMinutes").value(25))
                .andExpect(jsonPath("$.ingredients[0].id").value(ingredientId))
                .andExpect(jsonPath("$.categories[0].id").value(soup))
                .andExpect(jsonPath("$.equipment[0].id").value(pan));
    }

    @ParameterizedTest
    @ValueSource(strings = {"products", "categories", "equipment"})
    void deletesUnusedDictionaryEntries(String dictionary) throws Exception {
        int id = Map.of("products", chicken, "categories", soup, "equipment", pan).get(dictionary);
        String path = "/api/v1/" + dictionary;

        mvc.perform(delete(path + "/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)]", id).isEmpty());
        mvc.perform(delete(path + "/{id}", id)).andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"categories", "equipment"})
    void deletingDictionaryEntryRemovesOnlyItsLinksFromAllRecipes(String dictionary) throws Exception {
        int removed = dictionary.equals("categories") ? soup : pan;
        int kept = dictionary.equals("categories") ? dinner : oven;
        var first = create(request("Soup", 25, false, Set.of(soup, dinner), Set.of(pan, oven)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        var second = create(request("Broth", 30, false, Set.of(soup), Set.of(pan)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        int firstId = JSON.readTree(first.getContentAsString()).get("id").asInt();
        int secondId = JSON.readTree(second.getContentAsString()).get("id").asInt();

        mvc.perform(delete("/api/v1/" + dictionary + "/{id}", removed)).andExpect(status().isNoContent());
        entityManager.clear();

        mvc.perform(get("/api/v1/" + dictionary))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)]", removed).isEmpty());
        mvc.perform(get(URL + "/{id}", firstId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$." + dictionary + ".length()").value(1))
                .andExpect(jsonPath("$." + dictionary + "[0].id").value(kept));
        mvc.perform(get(URL + "/{id}", secondId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$." + dictionary).isEmpty());
    }

    @Test
    void refusesToDeleteProductUsedInRecipes() throws Exception {
        create(request("Soup", 25, false, Set.of(soup), Set.of(pan))).andExpect(status().isCreated());

        mvc.perform(delete("/api/v1/products/{id}", chicken))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString("используется в рецептах")));
    }

    @Test
    void deletingAnUnusedProductAlsoDeletesItsStock() throws Exception {
        jdbc.sql("insert into stock(product_id, amount, unit) values (:id, 100, 'G')")
                .param("id", chicken).update();

        mvc.perform(delete("/api/v1/products/{id}", chicken)).andExpect(status().isNoContent());

        assertThat(jdbc.sql("select count(*) from stock where product_id = :id")
                .param("id", chicken).query(Long.class).single()).isZero();
    }

    @Test
    void combinesSearchFiltersAndPaginatesByCookingTime() throws Exception {
        create(request("Суп быстрый", 15, true, Set.of(soup, dinner), Set.of(pan, oven)))
                .andExpect(status().isCreated());
        create(request("Суп второй", 20, true, Set.of(soup), Set.of(pan))).andExpect(status().isCreated());
        create(request("Суп долгий", 40, true, Set.of(soup), Set.of(pan))).andExpect(status().isCreated());
        create(request("Суп комнатный", 10, false, Set.of(soup), Set.of(pan))).andExpect(status().isCreated());
        create(request("Суп без посуды", 10, true, Set.of(soup), Set.of())).andExpect(status().isCreated());
        create(request("Суп без категории", 10, true, Set.of(), Set.of(pan))).andExpect(status().isCreated());
        create(request("Каша", 10, true, Set.of(soup), Set.of(pan))).andExpect(status().isCreated());

        mvc.perform(get(URL).param("q", "  сУп ")
                        .param("categoryIds", soup + "," + dinner)
                        .param("equipmentIds", String.valueOf(pan), String.valueOf(oven))
                        .param("maxTotalMinutes", "20").param("freezable", "true")
                        .param("size", "1").param("page", "1").param("sort", "totalMinutes,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Суп второй"))
                .andExpect(jsonPath("$.content[0].ingredients").doesNotExist());
    }

    @Test
    void treatsSearchWildcardsAsTextAndValidatesSort() throws Exception {
        create(request("Soup 100%", 10, false, Set.of(), Set.of())).andExpect(status().isCreated());
        create(request("Soup 100 bowls", 10, false, Set.of(), Set.of())).andExpect(status().isCreated());

        mvc.perform(get(URL).param("q", "100%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value(endsWith("100%")));
        mvc.perform(get(URL).param("sort", "description,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
    }

    @Test
    void returnsFieldErrorsForInvalidRecipeRequests() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'ingredients')]").isNotEmpty());

        create(request("Impossible times", 1, false, Set.of(), Set.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("totalMinutes"));

        var invalidIngredient = new RecipeRequest.Ingredient(null, chicken, null, null, false);
        create(new RecipeRequest("Soup", "Description", 1, 0, 10, true, null,
                List.of(invalidIngredient), List.of("Cook"), Set.of(), Set.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ingredients[0].amount"));

        create(request("Unknown category", 10, false, Set.of(Integer.MAX_VALUE), Set.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("categoryIds"));
    }

    @Test
    void rejectsFreezingNoteForRecipeThatCannotBeFrozen() throws Exception {
        var ingredient = new RecipeRequest.Ingredient(null, chicken, new BigDecimal("0.125"), Unit.KG, false);
        var request = new RecipeRequest("Soup", "Description", 2, 5, 15, false, "Заморозить порциями",
                List.of(ingredient), List.of("Cook"), Set.of(), Set.of());

        create(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("freezingNoteAllowed"));
    }

    @Test
    void acceptsOmittedFlagsAndReportsMalformedJson() throws Exception {
        String request = """
                {
                  "title": "Chicken soup",
                  "description": "Description",
                  "servings": 2,
                  "activeMinutes": 5,
                  "totalMinutes": 10,
                  "ingredients": [{"productId": %d, "amount": 0.125, "unit": "KG"}],
                  "steps": ["Cook"]
                }
                """.formatted(chicken);
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.freezable").value(false))
                .andExpect(jsonPath("$.ingredients[0].toTaste").value(false));

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    private RecipeRequest request(String title, int totalMinutes, boolean freezable, Set<Integer> categories,
                                  Set<Integer> equipment) {
        return new RecipeRequest(title, "Description", 2, 5, totalMinutes, freezable, null,
                List.of(new RecipeRequest.Ingredient(null, chicken, new BigDecimal("0.125"), Unit.KG, false),
                        new RecipeRequest.Ingredient(null, salt, null, null, true)),
                List.of("Cook", "Serve"), categories, equipment);
    }

    private ResultActions create(RecipeRequest request) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(request)));
    }
}
