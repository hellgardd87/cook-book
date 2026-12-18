package ru.kultishov.cookbook.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Integer> {
    boolean existsByName(String name);

    @Modifying
    @Query("delete from Product product where product.id = :id")
    void deleteEntryById(@Param("id") int id);
}
