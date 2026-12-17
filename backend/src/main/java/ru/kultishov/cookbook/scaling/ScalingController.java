package ru.kultishov.cookbook.scaling;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.kultishov.cookbook.scaling.dto.ScalingRequest;
import ru.kultishov.cookbook.scaling.dto.ScalingResponse;

@RestController
public class ScalingController {
    private final ScalingService scalingService;

    public ScalingController(ScalingService scalingService) {
        this.scalingService = scalingService;
    }

    @PostMapping("/api/v1/recipes/{recipeId}/scale")
    public ScalingResponse scale(@PathVariable @Positive Integer recipeId,
                                 @Valid @RequestBody ScalingRequest request) {
        return scalingService.scale(recipeId, request);
    }
}
