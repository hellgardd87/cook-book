package ru.kultishov.cookbook.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.kultishov.cookbook.product.dto.ProductRequest;
import ru.kultishov.cookbook.product.dto.ProductResponse;
import ru.kultishov.cookbook.product.exception.ProductAlreadyExistsException;
import ru.kultishov.cookbook.product.exception.ProductNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTests {
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void createsProductAndReturnsSavedProduct() {
        ProductRequest request = new ProductRequest("  Молоко  ");
        Product saved = mock(Product.class);
        when(saved.getId()).thenReturn(15);
        when(saved.getName()).thenReturn("МОЛОКО");
        when(productRepository.existsByName("МОЛОКО")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenReturn(saved);

        ProductResponse response = productService.create(request);

        verify(productRepository).save(argThat(product -> "МОЛОКО".equals(product.getName())));
        assertEquals(new ProductResponse(15, "МОЛОКО"), response);
    }

    @Test
    void rejectsDuplicateWithoutSaving() {
        ProductRequest request = new ProductRequest("  Молоко  ");
        when(productRepository.existsByName("МОЛОКО")).thenReturn(true);

        assertThrows(ProductAlreadyExistsException.class, () -> productService.create(request));
        verify(productRepository, never()).save(any());
    }

    @Test
    void returnsProductById() {
        Product product = mock(Product.class);
        when(product.getId()).thenReturn(15);
        when(product.getName()).thenReturn("МОЛОКО");
        when(productRepository.findById(15)).thenReturn(Optional.of(product));

        assertEquals(new ProductResponse(15, "МОЛОКО"), productService.findById(15));
    }

    @Test
    void throwsWhenProductIsMissing() {
        when(productRepository.findById(15)).thenReturn(Optional.empty());

        assertThrows(ProductNotFoundException.class, () -> productService.findById(15));
    }
}
