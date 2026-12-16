package ru.kultishov.cookbook.unit;

import java.math.BigDecimal;

public enum Unit {
    G(Dimension.MASS, 1),
    KG(Dimension.MASS, 1000),
    ML(Dimension.VOLUME, 1),
    L(Dimension.VOLUME, 1000),
    PCS(Dimension.COUNT, 1);

    private final Dimension dimension;
    private final BigDecimal factor; // коэффициент перевода в базовую единицу измерения

    Unit(Dimension dimension, int factor) {
        this.dimension = dimension;
        this.factor = BigDecimal.valueOf(factor);
    }

    public Dimension getDimension() {
        return dimension;
    }

    public BigDecimal getFactor() {
        return factor;
    }

    public boolean isCompatibleWith(Unit other) {
        return this.dimension == other.dimension;
    }

    public BigDecimal convertTo(BigDecimal amount, Unit target) {
        if (!isCompatibleWith(target)) {
            throw new IllegalArgumentException("Несовместимые единицы измерения");
        }
        return amount.multiply(this.factor).divide(target.factor);
    }
}
