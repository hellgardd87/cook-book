package ru.kultishov.cookbook;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EquipmentApiTests {
    private static final String URL = "/api/v1/equipment";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Test
    void returnsEmptyListBeforeFirstEquipment() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsEquipmentAndListsItByName() throws Exception {
        create("  Сковорода  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("СКОВОРОДА"));
        create("блендер").andExpect(status().isCreated());

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("БЛЕНДЕР"))
                .andExpect(jsonPath("$[1].name").value("СКОВОРОДА"));
    }

    @Test
    void rejectsDuplicateIgnoringCaseAndOuterSpaces() throws Exception {
        create("Сковорода").andExpect(status().isCreated());
        create("  сКоВоРоДа ")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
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
        create("   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));
        create("а".repeat(256)).andExpect(status().isBadRequest());
    }

    private ResultActions create(String name) throws Exception {
        return mvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("name", name))));
    }
}
