package ru.kultishov.cookbook.recipe;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.category.CategoryRepository;
import ru.kultishov.cookbook.equipment.EquipmentRepository;
import ru.kultishov.cookbook.product.Product;
import ru.kultishov.cookbook.product.ProductRepository;
import ru.kultishov.cookbook.recipe.Photo.RecipePhotoRepository;
import ru.kultishov.cookbook.recipe.dto.RecipeFilter;
import ru.kultishov.cookbook.recipe.dto.RecipeRequest;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.recipe.dto.RecipeSummaryResponse;
import ru.kultishov.cookbook.recipe.exception.RecipeNotFoundException;
import ru.kultishov.cookbook.recipe.exception.RecipeValidationException;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class RecipeService {
    private static final Set<String> CATALOG_SORT_FIELDS = Set.of("title", "totalMinutes");

    private final RecipeRepository recipeRepository;
    private final RecipePhotoRepository photoRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final EquipmentRepository equipmentRepository;

    public RecipeService(RecipeRepository recipeRepository, RecipePhotoRepository photoRepository,
                         ProductRepository productRepository, CategoryRepository categoryRepository,
                         EquipmentRepository equipmentRepository) {
        this.recipeRepository = recipeRepository;
        this.photoRepository = photoRepository;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.equipmentRepository = equipmentRepository;
    }

    public Page<RecipeSummaryResponse> findAll(RecipeFilter filter, Pageable pageable) {
        Sort sort = pageable.getSortOr(Sort.by("title"));
        for (Sort.Order order : sort) {
            if (!CATALOG_SORT_FIELDS.contains(order.getProperty())) {
                throw new RecipeValidationException("sort", "Сортировать можно по title или totalMinutes");
            }
        }
        Pageable catalogPage = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                sort.and(Sort.by("id")));
        Page<Recipe> recipes = recipeRepository.findAll(RecipeSpecifications.matching(filter), catalogPage);
        Set<Integer> withPhotos = recipes.hasContent()
                ? photoRepository.findRecipeIdsWithPhoto(recipes.stream().map(Recipe::getId).toList())
                : Set.of();
        return recipes.map(recipe -> RecipeSummaryResponse.from(recipe,
                withPhotos.contains(recipe.getId()) ? photoUrl(recipe.getId()) : null));
    }

    public RecipeResponse findById(Integer id) {
        return recipeRepository.findById(id).map(this::responseWithPhoto)
                .orElseThrow(() -> new RecipeNotFoundException(id));
    }

    @Transactional
    public RecipeResponse create(RecipeRequest request) {
        return RecipeResponse.from(save(new Recipe(), request), null);
    }

    @Transactional
    public RecipeResponse update(Integer id, RecipeRequest request) {
        return responseWithPhoto(save(findForUpdate(id), request));
    }

    @Transactional
    public void delete(Integer id) {
        recipeRepository.delete(findForUpdate(id));
    }

    private Recipe findForUpdate(Integer id) {
        return recipeRepository.findByIdForUpdate(id).orElseThrow(() -> new RecipeNotFoundException(id));
    }

    private RecipeResponse responseWithPhoto(Recipe recipe) {
        Integer id = recipe.getId();
        return RecipeResponse.from(recipe, photoRepository.existsById(id) ? photoUrl(id) : null);
    }

    private String photoUrl(Integer recipeId) {
        return "/api/v1/recipes/" + recipeId + "/photo";
    }

    private Recipe save(Recipe recipe, RecipeRequest request) {
        if (request.activeMinutes() > request.totalMinutes()) {
            throw new RecipeValidationException("totalMinutes", "Общее время не может быть меньше активного");
        }
        var categories = findReferences(categoryRepository, request.categoryIds(), "categoryIds");
        var equipment = findReferences(equipmentRepository, request.equipmentIds(), "equipmentIds");
        replaceIngredients(recipe, request.ingredients());
        recipe.changeDetails(request.title(), request.description(), request.servings(), request.activeMinutes(),
                request.totalMinutes(), request.freezable(), request.freezingNote());
        recipe.replaceSteps(request.steps());
        recipe.replaceCategories(categories);
        recipe.replaceEquipment(equipment);
        return recipeRepository.saveAndFlush(recipe);
    }

    private void replaceIngredients(Recipe recipe, List<RecipeRequest.Ingredient> requested) {
        Set<Integer> productIds = requested.stream().map(RecipeRequest.Ingredient::productId)
                .collect(Collectors.toSet());
        Map<Integer, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Integer, RecipeIngredient> existing = recipe.getIngredients().stream()
                .collect(Collectors.toMap(RecipeIngredient::getId, Function.identity()));
        Set<Integer> retainedIds = new HashSet<>();
        for (int index = 0; index < requested.size(); index++) {
            RecipeRequest.Ingredient ingredient = requested.get(index);
            String field = "ingredients[" + index + "]";
            Product product = products.get(ingredient.productId());
            if (product == null) {
                throw new RecipeValidationException(field + ".productId", "Продукт не найден");
            }
            validateQuantity(ingredient, field);

            Integer id = ingredient.id();
            if (id == null) {
                recipe.addIngredient(product, ingredient.amount(), ingredient.unit(), ingredient.toTaste());
            } else {
                RecipeIngredient current = existing.get(id);
                if (current == null || !retainedIds.add(id)) {
                    throw new RecipeValidationException(field + ".id", "Укажите уникальный ID ингредиента этого рецепта");
                }
                current.change(product, ingredient.amount(), ingredient.unit(), ingredient.toTaste());
            }
        }
        recipe.removeOmittedIngredients(retainedIds);
    }

    private void validateQuantity(RecipeRequest.Ingredient ingredient, String field) {
        if (ingredient.toTaste()) {
            if (ingredient.amount() != null || ingredient.unit() != null) {
                throw new RecipeValidationException(field, "Для ингредиента по вкусу количество и единица не нужны");
            }
            return;
        }
        if (ingredient.amount() == null) {
            throw new RecipeValidationException(field + ".amount", "Укажите количество ингредиента");
        }
        if (ingredient.unit() == null) {
            throw new RecipeValidationException(field + ".unit", "Укажите единицу измерения ингредиента");
        }
    }

    private <T> List<T> findReferences(JpaRepository<T, Integer> repository, Set<Integer> ids, String field) {
        List<T> references = repository.findAllById(ids);
        if (references.size() != ids.size()) {
            throw new RecipeValidationException(field, "В справочнике отсутствует один из указанных ID");
        }
        return references;
    }
}
