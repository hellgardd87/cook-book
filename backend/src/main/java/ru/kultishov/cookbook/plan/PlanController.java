package ru.kultishov.cookbook.plan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.kultishov.cookbook.recipe.dto.ScalingRequest;

import java.util.Set;

@RestController
@RequestMapping("/api/v1/plan")
public class PlanController {
    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    public PlanResponse getPlan(@RequestParam(defaultValue = "") Set<@Positive Integer> includeProductIds) {
        return planService.getPlan(includeProductIds);
    }

    @PutMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replace(@PathVariable @Positive Integer recipeId, @Valid @RequestBody ScalingRequest request) {
        planService.replace(recipeId, request);
    }

    @DeleteMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable @Positive Integer recipeId) {
        planService.remove(recipeId);
    }
}
