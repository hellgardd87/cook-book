package ru.kultishov.cookbook.recipe.Photo;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.kultishov.cookbook.recipe.RecipeRepository;
import ru.kultishov.cookbook.recipe.exception.RecipeNotFoundException;
import ru.kultishov.cookbook.recipe.exception.RecipeValidationException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class RecipePhotoService {
    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_SIDE = 4096;

    private final RecipeRepository recipeRepository;
    private final RecipePhotoRepository photoRepository;

    public RecipePhotoService(RecipeRepository recipeRepository, RecipePhotoRepository photoRepository) {
        this.recipeRepository = recipeRepository;
        this.photoRepository = photoRepository;
    }

    public Optional<RecipePhoto> findByRecipeId(Integer recipeId) {
        return photoRepository.findById(recipeId);
    }

    @Transactional
    public void replace(Integer recipeId, MultipartFile photo) {
        if (photo.isEmpty() || photo.getSize() > MAX_BYTES) {
            throw invalidPhoto("Выберите изображение размером до 5 МБ");
        }

        try {
            byte[] data = photo.getBytes();
            String contentType = validateImage(data);
            recipeRepository.findByIdForUpdate(recipeId).orElseThrow(() -> new RecipeNotFoundException(recipeId));
            photoRepository.upsert(recipeId, contentType, data);
        } catch (IOException exception) {
            throw invalidPhoto("Не удалось прочитать изображение");
        }
    }

    private String validateImage(byte[] data) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidPhoto("Выберите изображение в формате JPEG или PNG");
            }
            ImageReader reader = readers.next();
            try {
                String contentType = switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                    case "jpeg" -> MediaType.IMAGE_JPEG_VALUE;
                    case "png" -> MediaType.IMAGE_PNG_VALUE;
                    default -> throw invalidPhoto("Выберите изображение в формате JPEG или PNG");
                };
                reader.setInput(input, true, true);
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    throw invalidPhoto("Размер изображения должен быть не больше 4096 × 4096 пикселей");
                }
                reader.read(0).flush();
                return contentType;
            } finally {
                reader.dispose();
            }
        }
    }

    private RecipeValidationException invalidPhoto(String message) {
        return new RecipeValidationException("photo", message);
    }
}
