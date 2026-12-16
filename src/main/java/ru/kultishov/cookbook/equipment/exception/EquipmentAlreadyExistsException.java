package ru.kultishov.cookbook.equipment.exception;

public class EquipmentAlreadyExistsException extends RuntimeException {

    public EquipmentAlreadyExistsException(String name) {
        super("Прибор \"" + name + "\" уже существует");
    }
}
