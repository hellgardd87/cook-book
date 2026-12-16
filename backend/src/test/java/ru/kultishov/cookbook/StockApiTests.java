package ru.kultishov.cookbook;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StockApiTests {
    private static final String URL = "/api/v1/stock";
    private static final String MASS = """
            {"alwaysAtHome":false,"amount":"300","unit":"G"}
            """;
    private static final String VOLUME = """
            {"alwaysAtHome":true,"amount":"1.25","unit":"L"}
            """;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    private Integer productId;

    @BeforeEach
    void addProduct() {
        productId = jdbc.queryForObject("INSERT INTO products (name) VALUES ('СЛИВКИ') RETURNING id", Integer.class);
    }

    @AfterEach
    void removeProduct() {
        jdbc.update("DELETE FROM products WHERE id = ?", productId);
    }

    @Test
    void replacesPreviousUnitAndAmount() throws Exception {
        mvc.perform(get(URL)).andExpect(content().json("[]"));
        replace(VOLUME).andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(productId))
                .andExpect(jsonPath("$.alwaysAtHome").value(true));
        replace(MASS).andExpect(status().isOk());
        replace(MASS).andExpect(status().isOk());
        mvc.perform(get(URL))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].alwaysAtHome").value(false))
                .andExpect(jsonPath("$[0].unit").value("G"))
                .andExpect(jsonPath("$[0].amount").value(300));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "999999999.123456", "0.300"})
    void preservesAmount(String amount) throws Exception {
        replace(MASS.replace("300", amount)).andExpect(status().isOk());
        mvc.perform(get(URL))
                .andExpect(jsonPath("$[0].amount").isNumber())
                .andExpect(jsonPath("$[0].amount").value(Double.parseDouble(amount)));
    }

    @Test
    void clearsAmountAndUnitWithoutLosingTheFlag() throws Exception {
        replace(VOLUME).andExpect(status().isOk());
        replace("""
                {"alwaysAtHome":true,"amount":null,"unit":null}
                """).andExpect(status().isOk());
        mvc.perform(get(URL))
                .andExpect(jsonPath("$[0].alwaysAtHome").value(true))
                .andExpect(jsonPath("$[0].amount").doesNotExist())
                .andExpect(jsonPath("$[0].unit").doesNotExist());
    }

    @Test
    void rejectsMultipleAmountsWithoutChangingExistingStock() throws Exception {
        replace(VOLUME).andExpect(status().isOk());
        replace("""
                {"alwaysAtHome":false,"quantities":[{"amount":"1","unit":"KG"},{"amount":"50","unit":"L"}]}
                """).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get(URL))
                .andExpect(jsonPath("$[0].alwaysAtHome").value(true))
                .andExpect(jsonPath("$[0].unit").value("L"))
                .andExpect(jsonPath("$[0].amount").value(1.25));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"-1\"", "\"0.0000001\"", "\"1000000000\"", "\"1,5\"", "null", "-0.1"})
    void rejectsInvalidAmounts(String amount) throws Exception {
        replace("""
                {"alwaysAtHome":false,"amount":%s,"unit":"G"}
                """.formatted(amount)).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"123, 123", "123.5, 123.5", "\"123.5\", 123.5", "\"1e3\", 1000"})
    void acceptsNumericAndStringAmounts(String amount, double expected) throws Exception {
        replace("""
                {"alwaysAtHome":false,"amount":%s,"unit":"G"}
                """.formatted(amount)).andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").isNumber())
                .andExpect(jsonPath("$.amount").value(expected));
    }

    @Test
    void rejectsInvalidRequestAndMissingProduct() throws Exception {
        replace("{\"amount\":null,\"unit\":null}").andExpect(status().isBadRequest());
        replace("{\"alwaysAtHome\":false}").andExpect(status().isBadRequest());
        replace(MASS.replace("\"G\"", "null")).andExpect(status().isBadRequest());
        replace(MASS.replace("\"G\"", "\"OZ\"")).andExpect(status().isBadRequest());
        mvc.perform(put(URL + "/0").contentType(MediaType.APPLICATION_JSON).content(MASS))
                .andExpect(status().isBadRequest());
        mvc.perform(put(URL + "/2147483647").contentType(MediaType.APPLICATION_JSON).content(MASS))
                .andExpect(status().isNotFound());
    }

    @Test
    void concurrentFirstWritesLeaveOneCompleteRequest() throws Exception {
        var start = new CyclicBarrier(2);
        int massStatus;
        int volumeStatus;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return replace(MASS).andReturn().getResponse().getStatus();
            });
            var second = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return replace(VOLUME).andReturn().getResponse().getStatus();
            });
            massStatus = first.get(15, TimeUnit.SECONDS);
            volumeStatus = second.get(15, TimeUnit.SECONDS);
        }
        var rows = jdbc.queryForList("""
                SELECT always_at_home, unit, amount FROM stock WHERE product_id = ?
                """, productId);
        assertThat(rows).hasSize(1);
        var row = rows.getFirst();
        boolean atHome = (boolean) row.get("always_at_home");
        assertThat(atHome ? volumeStatus : massStatus).isEqualTo(200);
        assertThat(atHome ? massStatus : volumeStatus).isIn(200, 500);
        assertThat(row.get("unit")).isEqualTo(atHome ? "L" : "G");
        assertThat(row.get("amount").toString()).isEqualTo(atHome ? "1.25" : "300");
    }

    private ResultActions replace(String body) throws Exception {
        return mvc.perform(put(URL + "/{id}", productId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
