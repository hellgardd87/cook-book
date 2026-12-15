package ru.kultishov.cookbook.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record CategoryRequest(
        @NotBlank
        @Size(max = 255)
        String name
) {
    public CategoryRequest {
        if (name != null) {
            name = name.strip().toUpperCase(Locale.ROOT);
        }
    }
}
