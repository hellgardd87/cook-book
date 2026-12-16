package ru.kultishov.cookbook.stock.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;

public record StockRequest(
        @JsonProperty(required = true)
        @PositiveOrZero
        @Digits(integer = 9, fraction = 6)
        BigDecimal amount,

        @JsonProperty(required = true)
        Unit unit,

        @NotNull
        Boolean alwaysAtHome
) {
    @AssertTrue(message = "Количество и единицу измерения нужно указывать вместе")
    public boolean isQuantityComplete() {
        return (amount == null) == (unit == null);
    }
}
