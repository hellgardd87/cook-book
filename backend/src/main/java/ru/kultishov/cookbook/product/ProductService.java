package ru.kultishov.cookbook.product;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kultishov.cookbook.product.dto.ProductRequest;
import ru.kultishov.cookbook.product.dto.ProductResponse;
import ru.kultishov.cookbook.product.exception.ProductAlreadyExistsException;
import ru.kultishov.cookbook.product.exception.ProductNotFoundException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProductService {
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<ProductResponse> findAll() {
        return productRepository.findAll(Sort.by("name")).stream()
                .map(ProductResponse::from)
                .toList();
    }

    public ProductResponse findById(Integer id) {
        return productRepository.findById(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        String name = request.name();
        if (productRepository.existsByName(name)) {
            throw new ProductAlreadyExistsException(name);
        }

        Product product = productRepository.save(new Product(name));
        return ProductResponse.from(product);
    }

    @Transactional
    public void delete(int id) {
        productRepository.deleteEntryById(id);
    }
}
