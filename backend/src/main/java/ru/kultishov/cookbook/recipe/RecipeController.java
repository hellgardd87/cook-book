package ru.kultishov.cookbook.recipe;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.kultishov.cookbook.recipe.dto.RecipeFilter;
import ru.kultishov.cookbook.recipe.dto.RecipeRequest;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.recipe.dto.RecipeSummaryResponse;

@RestController
@RequestMapping("/api/v1/recipes")
public class RecipeController {
    private final RecipeService recipeService;

    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @GetMapping
    public PagedModel<RecipeSummaryResponse> findAll(@Valid @ModelAttribute RecipeFilter filter, Pageable pageable) {
        return new PagedModel<>(recipeService.findAll(filter, pageable));
    }

    @GetMapping("/{id}")
    public RecipeResponse findById(@PathVariable Integer id) {
        return recipeService.findById(id);
    }

    @PostMapping
    public ResponseEntity<RecipeResponse> create(@Valid @RequestBody RecipeRequest request) {
        RecipeResponse recipe = recipeService.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(recipe.id()).toUri();
        return ResponseEntity.created(location).body(recipe);
    }

    @PutMapping("/{id}")
    public RecipeResponse update(@PathVariable Integer id, @Valid @RequestBody RecipeRequest request) {
        return recipeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        recipeService.delete(id);
    }
}
