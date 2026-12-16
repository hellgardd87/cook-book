package ru.kultishov.cookbook.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;

@Entity
@Table(name = "stock")
public class Stock {
    @Id
    @Column(name = "product_id")
    private Integer productId;

    @Column(name = "amount")
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit", length = 8)
    private Unit unit;

    @Column(name = "always_at_home", nullable = false)
    private boolean alwaysAtHome;

    protected Stock() {}

    Stock(Integer productId, BigDecimal amount, Unit unit, boolean alwaysAtHome) {
        this.productId = productId;
        this.amount = amount;
        this.unit = unit;
        this.alwaysAtHome = alwaysAtHome;
    }

    public Integer getProductId() {
        return productId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Unit getUnit() {
        return unit;
    }

    public boolean isAlwaysAtHome() {
        return alwaysAtHome;
    }
}
