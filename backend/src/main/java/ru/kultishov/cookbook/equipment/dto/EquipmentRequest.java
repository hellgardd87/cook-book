package ru.kultishov.cookbook.equipment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record EquipmentRequest(
        @NotBlank
        @Size(max = 255)
        String name
) {
    public EquipmentRequest {
        if (name != null) {
            name = name.strip().toUpperCase(Locale.ROOT);
        }
    }
}
