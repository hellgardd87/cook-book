package ru.kultishov.cookbook;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class RecipePhotoApiTests {
    private static final String RECIPES = "/api/v1/recipes";

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired EntityManager entityManager;

    private Integer recipeId;
    private String photoUrl;

    @BeforeEach
    void addRecipe() {
        recipeId = jdbc.sql("""
                INSERT INTO recipes(title, description, servings, active_minutes, total_minutes)
                VALUES ('Soup', 'Description', 2, 10, 15) RETURNING id
                """).query(Integer.class).single();
        photoUrl = RECIPES + "/" + recipeId + "/photo";
    }

    @Test
    void publishesPhotoUrlAndServesTheStoredImage() throws Exception {
        mvc.perform(get(photoUrl)).andExpect(status().isNotFound());
        byte[] image = image("png");
        upload(photoUrl, image).andExpect(status().isNoContent());

        mvc.perform(get(photoUrl)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG)).andExpect(content().bytes(image));
        mvc.perform(get(RECIPES + "/{id}", recipeId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value(photoUrl));
        mvc.perform(get(RECIPES).param("q", "Soup")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].photoUrl").value(photoUrl));
    }

    @Test
    void replacesThePhotoAndDeletesItWithTheRecipe() throws Exception {
        upload(photoUrl, image("png")).andExpect(status().isNoContent());
        byte[] replacement = image("jpeg");
        upload(photoUrl, replacement).andExpect(status().isNoContent());
        mvc.perform(get(photoUrl)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG)).andExpect(content().bytes(replacement));

        mvc.perform(delete(RECIPES + "/{id}", recipeId)).andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get(photoUrl)).andExpect(status().isNotFound());
        assertThat(jdbc.sql("SELECT count(*) FROM recipe_photos WHERE recipe_id = :id")
                .param("id", recipeId).query(Long.class).single()).isZero();
    }

    @Test
    void deletesOnlyThePhotoAndAllowsRetry() throws Exception {
        upload(photoUrl, image("png")).andExpect(status().isNoContent());

        mvc.perform(delete(photoUrl)).andExpect(status().isNoContent());
        mvc.perform(delete(photoUrl)).andExpect(status().isNoContent());

        mvc.perform(get(photoUrl)).andExpect(status().isNotFound());
        mvc.perform(get(RECIPES + "/{id}", recipeId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());
        mvc.perform(get(RECIPES).param("q", "Soup")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].photoUrl").doesNotExist());
        mvc.perform(delete(RECIPES + "/2147483647/photo")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidImageAndUnknownRecipe() throws Exception {
        upload(photoUrl, new byte[]{1, 2, 3}).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("photo"));
        mvc.perform(get(photoUrl)).andExpect(status().isNotFound());

        upload(RECIPES + "/2147483647/photo", image("png")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPE_NOT_FOUND"));
    }

    private ResultActions upload(String url, byte[] image) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, url)
                .file(new MockMultipartFile("photo", "dish", MediaType.APPLICATION_OCTET_STREAM_VALUE, image)));
    }

    private byte[] image(String format) throws IOException {
        var image = new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, format, bytes);
        return bytes.toByteArray();
    }
}
