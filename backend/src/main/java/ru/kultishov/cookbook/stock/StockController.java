package ru.kultishov.cookbook.stock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.kultishov.cookbook.stock.dto.StockRequest;
import ru.kultishov.cookbook.stock.dto.StockResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stock")
public class StockController {
    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    public List<StockResponse> findAll() {
        return stockService.findAll();
    }

    @PutMapping("/{productId}")
    public StockResponse replace(@PathVariable @Positive Integer productId,
                                 @Valid @RequestBody StockRequest request) {
        return stockService.replace(productId, request);
    }
}
