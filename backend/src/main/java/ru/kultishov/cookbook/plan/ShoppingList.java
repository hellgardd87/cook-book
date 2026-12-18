package ru.kultishov.cookbook.plan;

import ru.kultishov.cookbook.plan.PlanResponse.ProductTotal;
import ru.kultishov.cookbook.recipe.Recipe;
import ru.kultishov.cookbook.recipe.RecipeIngredient;
import ru.kultishov.cookbook.stock.dto.StockResponse;
import ru.kultishov.cookbook.unit.Dimension;
import ru.kultishov.cookbook.unit.Unit;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

class ShoppingList {
    private static final MathContext PRECISION = new MathContext(15, RoundingMode.HALF_UP);
    private record ProductKey(Integer productId, Dimension dimension) {}

    private final Map<ProductKey, RecipeIngredient> products = new LinkedHashMap<>();
    private final Map<ProductKey, BigDecimal> totals = new HashMap<>();

    void add(Recipe recipe, BigDecimal servings) {
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            Unit unit = ingredient.getUnit();
            ProductKey key = new ProductKey(ingredient.getProduct().getId(), ingredient.isToTaste() ? null : unit.getDimension());
            products.putIfAbsent(key, ingredient);
            if (ingredient.isToTaste()) {
                continue;
            }

            // Суммируем в граммах, миллилитрах или штуках до вычитания запаса.
            BigDecimal amount = ingredient.getAmount().multiply(unit.getFactor()).multiply(servings)
                    .divide(BigDecimal.valueOf(recipe.getServings()), MathContext.DECIMAL128);
            totals.merge(key, amount, BigDecimal::add);
        }
    }

    List<ProductTotal> calculate(List<StockResponse> stocks, Set<Integer> includeProductIds) {
        Map<Integer, StockResponse> byProduct = new HashMap<>();
        for (StockResponse stock : stocks) {
            byProduct.put(stock.productId(), stock);
        }
        List<ProductTotal> result = new ArrayList<>();
        for (var entry : products.entrySet()) {
            ProductKey key = entry.getKey();
            Integer id = key.productId();
            String name = entry.getValue().getProduct().getName();
            StockResponse stock = byProduct.get(id);
            boolean alwaysAtHome = stock != null && stock.alwaysAtHome();
            boolean excluded = alwaysAtHome && !includeProductIds.contains(id);
            if (entry.getValue().isToTaste()) {
                result.add(new ProductTotal(id, name, null, null, null, null, true, alwaysAtHome, excluded));
                continue;
            }

            Unit base = switch (key.dimension()) {
                case MASS -> Unit.G;
                case VOLUME -> Unit.ML;
                case COUNT -> Unit.PCS;
            };
            BigDecimal total = totals.get(key).round(PRECISION);
            Unit unit = base.displayUnit(total);
            BigDecimal required = base.convertTo(total, unit);
            BigDecimal available = BigDecimal.ZERO;
            if (stock != null && stock.unit() != null && stock.unit().isCompatibleWith(unit)) {
                available = stock.unit().convertTo(stock.amount(), unit);
            }
            BigDecimal missing = excluded ? BigDecimal.ZERO : required.subtract(available).max(BigDecimal.ZERO);
            result.add(new ProductTotal(id, name, unit, required, available, missing, false, alwaysAtHome, excluded));
        }
        return result;
    }
}
