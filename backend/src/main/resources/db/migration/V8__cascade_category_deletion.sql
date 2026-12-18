ALTER TABLE recipe_categories
    DROP CONSTRAINT recipe_categories_category_id_fkey,
    ADD CONSTRAINT recipe_categories_category_id_fkey
        FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE;
