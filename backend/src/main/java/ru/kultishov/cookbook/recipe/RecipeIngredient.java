package ru.kultishov.cookbook.recipe;

import jakarta.persistence.*;
import ru.kultishov.cookbook.product.Product;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;

@Entity
@Table(name = "recipe_ingredients")
public class RecipeIngredient {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(columnDefinition = "numeric")
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(length = 8)
    private Unit unit;

    @Column(nullable = false)
    private boolean toTaste;

    protected RecipeIngredient() {}

    RecipeIngredient(Recipe recipe, Product product, BigDecimal amount, Unit unit, boolean toTaste) {
        this.recipe = recipe;
        change(product, amount, unit, toTaste);
    }

    void change(Product product, BigDecimal amount, Unit unit, boolean toTaste) {
        this.product = product;
        this.amount = amount;
        this.unit = unit;
        this.toTaste = toTaste;
    }

    public Integer getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Unit getUnit() {
        return unit;
    }

    public boolean isToTaste() {
        return toTaste;
    }
}
