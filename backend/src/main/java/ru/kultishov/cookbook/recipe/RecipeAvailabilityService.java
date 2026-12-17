package ru.kultishov.cookbook.recipe;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.recipe.dto.AvailabilityResponse;
import ru.kultishov.cookbook.recipe.dto.AvailabilityResponse.Item;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse.Ingredient;
import ru.kultishov.cookbook.stock.StockService;
import ru.kultishov.cookbook.stock.dto.StockResponse;
import ru.kultishov.cookbook.unit.Dimension;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class RecipeAvailabilityService {
    private static final MathContext PRECISION = new MathContext(15, RoundingMode.HALF_UP);
    private final RecipeService recipeService;
    private final StockService stockService;

    public RecipeAvailabilityService(RecipeService recipeService, StockService stockService) {
        this.recipeService = recipeService;
        this.stockService = stockService;
    }

    public AvailabilityResponse calculate(Integer recipeId, Integer servings) {
        RecipeResponse recipe = recipeService.findById(recipeId);
        int targetServings = servings == null ? recipe.servings() : servings;
        Map<Integer, StockResponse> stocks = new HashMap<>();
        for (StockResponse stock : stockService.findAll()) {
            stocks.put(stock.productId(), stock);
        }

        List<Item> items = new ArrayList<>();
        for (Ingredient ingredient : combine(recipe.ingredients())) {
            StockResponse stock = stocks.get(ingredient.productId());
            items.add(calculateItem(ingredient, stock, recipe.servings(), targetServings));
        }
        Integer maximum = items.stream()
                .filter(item -> !item.alwaysAtHome())
                .map(Item::maxServings)
                .min(Integer::compareTo)
                .orElse(null);
        return new AvailabilityResponse(recipeId, targetServings, maximum, items);
    }

    private record ProductKey(Integer productId, Dimension dimension) {}

    private List<Ingredient> combine(List<Ingredient> ingredients) {
        Map<ProductKey, Ingredient> totals = new LinkedHashMap<>();
        for (Ingredient ingredient : ingredients) {
            if (ingredient.toTaste()) {
                continue;
            }
            ProductKey key = new ProductKey(ingredient.productId(), ingredient.unit().getDimension());
            totals.merge(key, ingredient, (first, next) -> {
                BigDecimal extra = next.unit().convertTo(next.amount(), first.unit());
                return new Ingredient(first.id(), first.productId(), first.productName(),
                        first.amount().add(extra), first.unit(), false);
            });
        }
        return List.copyOf(totals.values());
    }

    private Item calculateItem(Ingredient ingredient, StockResponse stock, int originalServings, int targetServings) {
        boolean alwaysAtHome = stock != null && stock.alwaysAtHome();
        BigDecimal available = BigDecimal.ZERO;
        if (stock != null && stock.unit() != null && stock.unit().isCompatibleWith(ingredient.unit())) {
            available = stock.unit().convertTo(stock.amount(), ingredient.unit());
        }

        BigDecimal portions = BigDecimal.valueOf(originalServings);
        BigDecimal required = ingredient.amount()
                .multiply(BigDecimal.valueOf(targetServings))
                .divide(portions, PRECISION);

        if (alwaysAtHome) {
            return new Item(ingredient.productId(), ingredient.productName(), ingredient.unit(),
                    required, available, BigDecimal.ZERO, true, null);
        }

        // Вычитаем запас до деления, чтобы округление не скрыло нехватку
        BigDecimal missing = required.subtract(available).max(BigDecimal.ZERO);

        /*
        Допустим у нас дома available ингредиента. В рецепте на Y порций нужно X этого ингредиента.
        Сколько нужно этого ингредиента на 1 порцию? X / Y.
        На сколько порций хватит домашних запасов? available / (X / Y).
        ИТОГО: (available * Y) / X
         */
        int maximum = available.multiply(portions)
                .divideToIntegralValue(ingredient.amount())
                .min(BigDecimal.valueOf(Integer.MAX_VALUE))
                .intValueExact();
        return new Item(ingredient.productId(), ingredient.productName(), ingredient.unit(),
                required, available, missing, false, maximum);
    }
}
