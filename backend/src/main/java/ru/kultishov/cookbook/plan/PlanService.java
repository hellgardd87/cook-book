package ru.kultishov.cookbook.plan;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.plan.PlanResponse.Dish;
import ru.kultishov.cookbook.recipe.Recipe;
import ru.kultishov.cookbook.recipe.RecipeRepository;
import ru.kultishov.cookbook.recipe.ScalingService;
import ru.kultishov.cookbook.recipe.dto.ScalingRequest;
import ru.kultishov.cookbook.stock.StockService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class PlanService {
    private final PlanRepository planRepository;
    private final RecipeRepository recipeRepository;
    private final ScalingService scalingService;
    private final StockService stockService;

    public PlanService(PlanRepository planRepository, RecipeRepository recipeRepository,
                       ScalingService scalingService, StockService stockService) {
        this.planRepository = planRepository;
        this.recipeRepository = recipeRepository;
        this.scalingService = scalingService;
        this.stockService = stockService;
    }

    @Transactional
    public void replace(Integer recipeId, ScalingRequest request) {
        BigDecimal servings = scalingService.calculateServings(recipeId, request);
        planRepository.save(new PlanEntry(recipeId, servings));
    }

    @Transactional
    public void remove(Integer recipeId) {
        planRepository.deleteById(recipeId);
    }

    public PlanResponse getPlan(Set<Integer> includeProductIds) {
        List<PlanEntry> entries = planRepository.findAllInCreationOrder();
        if (entries.isEmpty()) {
            return new PlanResponse(List.of(), List.of());
        }

        List<Integer> ids = entries.stream().map(PlanEntry::getRecipeId).toList();
        Map<Integer, Recipe> recipesById = new HashMap<>();
        for (Recipe recipe : recipeRepository.findAllByIdIn(ids)) {
            recipesById.put(recipe.getId(), recipe);
        }

        List<Dish> dishes = new ArrayList<>();
        ShoppingList shopping = new ShoppingList();
        for (PlanEntry entry : entries) {
            Recipe recipe = recipesById.get(entry.getRecipeId());
            if (recipe == null) {
                continue;
            }
            BigDecimal servings = entry.getServings();
            // Добавляем блюдо в список для отображения на фронтенде
            dishes.add(new Dish(recipe.getId(), recipe.getTitle(), servings));
            // Передаём полноценный рецепт и желаемое количество порций для расчёта покупок
            shopping.add(recipe, servings);
        }
        return new PlanResponse(dishes, shopping.calculate(stockService.findAll(), includeProductIds));
    }
}
