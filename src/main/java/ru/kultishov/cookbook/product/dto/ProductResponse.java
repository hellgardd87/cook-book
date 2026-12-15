package ru.kultishov.cookbook.product.dto;

import ru.kultishov.cookbook.product.Product;

public record ProductResponse(
        Integer id,
        String name
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName());
    }
}
