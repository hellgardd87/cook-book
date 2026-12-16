package ru.kultishov.cookbook;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.category.CategoryService;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class CategoryApiTests {
    private static final String URL = "/api/v1/categories";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @MockitoSpyBean
    CategoryService categoryService;

    @Test
    void returnsEmptyListBeforeFirstCategory() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsCategoriesAndListsThemByName() throws Exception {
        create("  Супы  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("СУПЫ"));
        create("выпечка").andExpect(status().isCreated());

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("ВЫПЕЧКА"))
                .andExpect(jsonPath("$[1].name").value("СУПЫ"));
    }

    @Test
    void rejectsDuplicateIgnoringCaseAndOuterSpaces() throws Exception {
        create("Выпечка").andExpect(status().isCreated());
        create("  вЫпЕчКа ").andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Категория «ВЫПЕЧКА» уже существует."));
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
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
        create("а".repeat(256)).andExpect(status().isBadRequest());
    }

    @Test
    void returnsGenericProblemDetailForUnexpectedException() throws Exception {
        String internalMessage = "Unexpected category service failure";
        doThrow(new IllegalStateException(internalMessage)).when(categoryService).findAll();

        mvc.perform(get(URL))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Что-то пошло не так"))
                .andExpect(content().string(not(containsString(internalMessage))));
    }

    private ResultActions create(String name) throws Exception {
        return mvc.perform(post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("name", name))));
    }
}