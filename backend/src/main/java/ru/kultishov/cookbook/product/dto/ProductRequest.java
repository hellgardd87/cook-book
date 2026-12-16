package ru.kultishov.cookbook.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record ProductRequest(
        @NotBlank
        @Size(max = 255)
        String name
) {
    public ProductRequest {
        // Нормализация
        if (name != null) {
            name = name.strip().toUpperCase(Locale.ROOT);
        }
    }
}
