package ru.kultishov.cookbook.category.exception;

public class CategoryAlreadyExistsException extends RuntimeException {
    public CategoryAlreadyExistsException(String name) {
        super("Категория «" + name + "» уже существует.");
    }
}

