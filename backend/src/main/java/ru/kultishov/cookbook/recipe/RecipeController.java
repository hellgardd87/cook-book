package ru.kultishov.cookbook.recipe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.kultishov.cookbook.recipe.photo.RecipePhotoService;
import ru.kultishov.cookbook.recipe.dto.RecipeFilter;
import ru.kultishov.cookbook.recipe.dto.RecipeRequest;
import ru.kultishov.cookbook.recipe.dto.RecipeResponse;
import ru.kultishov.cookbook.recipe.dto.RecipeSummaryResponse;
import ru.kultishov.cookbook.recipe.dto.AvailabilityResponse;
import ru.kultishov.cookbook.recipe.dto.ScalingRequest;
import ru.kultishov.cookbook.recipe.dto.ScalingResponse;

@RestController
@RequestMapping("/api/v1/recipes")
public class RecipeController {
    private final RecipeService recipeService;
    private final RecipePhotoService photoService;
    private final ScalingService scalingService;
    private final RecipeAvailabilityService availabilityService;

    public RecipeController(RecipeService recipeService, RecipePhotoService photoService,
                            ScalingService scalingService, RecipeAvailabilityService availabilityService) {
        this.recipeService = recipeService;
        this.photoService = photoService;
        this.scalingService = scalingService;
        this.availabilityService = availabilityService;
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

    @PostMapping("/{recipeId}/scale")
    public ScalingResponse scale(@PathVariable @Positive Integer recipeId,
                                 @Valid @RequestBody ScalingRequest request) {
        return scalingService.scale(recipeId, request);
    }

    @GetMapping("/{recipeId}/availability")
    public AvailabilityResponse availability(@PathVariable @Positive Integer recipeId,
                                             @RequestParam(required = false) @Positive Integer servings) {
        return availabilityService.calculate(recipeId, servings);
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> findPhoto(@PathVariable Integer id) {
        return photoService.findByRecipeId(id)
                .map(photo -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(photo.getContentType()))
                        .cacheControl(CacheControl.noStore())
                        .header("X-Content-Type-Options", "nosniff")
                        .body(photo.getData()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping(path = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replacePhoto(@PathVariable Integer id, @RequestPart("photo") MultipartFile photo) {
        photoService.replace(id, photo);
    }

    @DeleteMapping("/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Integer id) {
        photoService.delete(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        recipeService.delete(id);
    }
}
