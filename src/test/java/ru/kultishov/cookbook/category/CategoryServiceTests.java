package ru.kultishov.cookbook.category;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import ru.kultishov.cookbook.category.dto.CategoryRequest;
import ru.kultishov.cookbook.category.dto.CategoryResponse;
import ru.kultishov.cookbook.category.exception.CategoryAlreadyExistsException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTests {
    @Mock
    private CategoryRepository repository;

    @InjectMocks
    private CategoryService service;

    @Test
    void createsCategoryAndReturnsSavedCategory() {
        CategoryRequest request = new CategoryRequest("  Выпечка  ");
        Category saved = mock(Category.class);
        when(saved.getId()).thenReturn(15);
        when(saved.getName()).thenReturn("ВЫПЕЧКА");
        when(repository.existsByName("ВЫПЕЧКА")).thenReturn(false);
        when(repository.save(any(Category.class))).thenReturn(saved);

        CategoryResponse response = service.create(request);

        verify(repository).save(argThat(category -> "ВЫПЕЧКА".equals(category.getName())));
        assertEquals(new CategoryResponse(15, "ВЫПЕЧКА"), response);
    }

    @Test
    void rejectsDuplicateWithoutSaving() {
        CategoryRequest request = new CategoryRequest("  вЫпЕчКа  ");
        when(repository.existsByName("ВЫПЕЧКА")).thenReturn(true);

        assertThrows(CategoryAlreadyExistsException.class, () -> service.create(request));
        verify(repository, never()).save(any(Category.class));
    }

    @Test
    void returnsCategoryResponsesSortedByName() {
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(15);
        when(category.getName()).thenReturn("ВЫПЕЧКА");
        when(repository.findAll(Sort.by("name"))).thenReturn(List.of(category));

        assertEquals(List.of(new CategoryResponse(15, "ВЫПЕЧКА")), service.findAll());
    }
}
