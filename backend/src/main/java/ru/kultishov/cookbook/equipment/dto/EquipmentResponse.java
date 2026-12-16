package ru.kultishov.cookbook.equipment.dto;

import ru.kultishov.cookbook.equipment.Equipment;

public record EquipmentResponse(Integer id, String name) {
    public static EquipmentResponse from(Equipment equipment) {
        return new EquipmentResponse(equipment.getId(), equipment.getName());
    }
}
