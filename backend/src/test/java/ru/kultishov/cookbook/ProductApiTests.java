package ru.kultishov.cookbook;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.product.ProductService;
import ru.kultishov.cookbook.product.dto.ProductRequest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ProductApiTests {

    private static final String URL = "/api/v1/products";

    @Autowired
    MockMvc mvc;

    @Autowired
    ProductService productService;

    @Test
    void returnsProductById() throws Exception {
        Integer id = productService.create(new ProductRequest("Молоко")).id();

        mvc.perform(get(URL + "/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("МОЛОКО"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveProductId(int id) throws Exception {
        mvc.perform(get(URL + "/{id}", id))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundForMissingProduct() throws Exception {
        mvc.perform(get(URL + "/{id}", 999999))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsEmptyListBeforeFirstProduct() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsProductsAndListsThemByName() throws Exception {
        create("  Молоко  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("МОЛОКО"));
        create("банан").andExpect(status().isCreated());

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("БАНАН"))
                .andExpect(jsonPath("$[1].name").value("МОЛОКО"));
    }

    @Test
    void rejectsDuplicateIgnoringCaseAndOuterSpaces() throws Exception {
        create("Сахар").andExpect(status().isCreated());
        create("  сАХАР ").andExpect(status().isConflict());
    }

    @Test
    void validatesLengthAfterNormalization() throws Exception {
        create(" " + "а".repeat(255) + " ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("А".repeat(255)));
        create("ß".repeat(128)).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMissingBlankAndTooLongNames() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        create("   ").andExpect(status().isBadRequest());
        create("а".repeat(256)).andExpect(status().isBadRequest());
    }

    private ResultActions create(String name) throws Exception {
        return mvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }
}
