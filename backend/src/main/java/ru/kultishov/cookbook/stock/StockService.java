package ru.kultishov.cookbook.stock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.product.ProductRepository;
import ru.kultishov.cookbook.product.exception.ProductNotFoundException;
import ru.kultishov.cookbook.stock.dto.StockRequest;
import ru.kultishov.cookbook.stock.dto.StockResponse;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class StockService {
    private final StockRepository stockRepository;
    private final ProductRepository productRepository;

    public StockService(StockRepository stockRepository, ProductRepository productRepository) {
        this.stockRepository = stockRepository;
        this.productRepository = productRepository;
    }

    public List<StockResponse> findAll() {
        return stockRepository.findAll().stream()
                .map(StockResponse::from)
                .toList();
    }

    @Transactional
    public StockResponse replace(Integer productId, StockRequest request) {
        if (!productRepository.existsById(productId)) {
            throw new ProductNotFoundException(productId);
        }

        Stock stock = new Stock(productId, request.amount(), request.unit(), request.alwaysAtHome());
        return StockResponse.from(stockRepository.save(stock));
    }
}
