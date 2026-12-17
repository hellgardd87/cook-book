package ru.kultishov.cookbook.category;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import ru.kultishov.cookbook.category.dto.CategoryRequest;
import ru.kultishov.cookbook.category.dto.CategoryResponse;
import ru.kultishov.cookbook.category.exception.CategoryAlreadyExistsException;

import java.util.List;


@Service
@Transactional(readOnly = true)
public class CategoryService {
    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository) {
        this.repository = repository;
    }

    public List<CategoryResponse> findAll() {
        return repository.findAll(Sort.by("name")).stream()
                .map(CategoryResponse::from)
                .toList();
     }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name();
        if (repository.existsByName(name)) {
            throw new CategoryAlreadyExistsException(name);
        }
        Category category = repository.save(new Category(name));
        return CategoryResponse.from(category);
    }

    @Transactional
    public void delete(int id) {
        repository.deleteEntryById(id);
    }
}
