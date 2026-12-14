package ru.kultishov.cookbook;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ProductsMigrationTests {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void generatesIdAndRejectsDuplicateNames() {
        Integer id = jdbc.queryForObject(
                "INSERT INTO products (name) VALUES (?) RETURNING id",
                Integer.class, "ТВОРОГ");

        assertNotNull(id);
        assertThrows(DuplicateKeyException.class,
                () -> jdbc.update("INSERT INTO products (name) VALUES (?)", "ТВОРОГ"));
    }

    @Test
    void rejectsNullName() {
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO products (name) VALUES (NULL)"));
    }
}
