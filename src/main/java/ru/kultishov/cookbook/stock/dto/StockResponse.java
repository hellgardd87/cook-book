package ru.kultishov.cookbook.stock.dto;

import ru.kultishov.cookbook.stock.Stock;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;

public record StockResponse(
        Integer productId,
        BigDecimal amount,
        Unit unit,
        boolean alwaysAtHome
) {
    public static StockResponse from(Stock stock) {
        return new StockResponse(stock.getProductId(), stock.getAmount(), stock.getUnit(), stock.isAlwaysAtHome());
    }
}
