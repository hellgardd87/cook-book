CREATE TABLE recipes (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    servings INT NOT NULL CHECK (servings > 0),
    active_minutes INT NOT NULL,
    total_minutes INT NOT NULL,
    freezable BOOLEAN NOT NULL DEFAULT FALSE,
    freezing_note TEXT,
);

CREATE TABLE recipe_ingredients (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipe_id INT NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    product_id INT NOT NULL REFERENCES products(id),
    amount NUMERIC,
    unit VARCHAR(8),
    to_taste BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT recipe_ingredients_quantity_check CHECK (
        (to_taste AND amount IS NULL AND unit IS NULL)
        OR (
            NOT to_taste
            AND amount IS NOT NULL AND amount > 0 AND amount < 'Infinity'::NUMERIC
            AND unit IS NOT NULL AND unit IN ('G', 'KG', 'ML', 'L', 'PCS')
        )
    )
);

CREATE INDEX recipe_ingredients_recipe_id_idx ON recipe_ingredients (recipe_id);

CREATE TABLE recipe_steps (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipe_id INT NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    position INT NOT NULL CHECK (position > 0),
    instruction TEXT NOT NULL,
    UNIQUE (recipe_id, position)
);

CREATE TABLE recipe_categories (
    recipe_id INT NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    category_id INT NOT NULL REFERENCES categories(id),
    PRIMARY KEY (recipe_id, category_id)
);

CREATE INDEX recipe_categories_category_id_idx ON recipe_categories (category_id, recipe_id);

CREATE TABLE recipe_equipment (
    recipe_id INT NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    equipment_id INT NOT NULL REFERENCES equipment(id),
    PRIMARY KEY (recipe_id, equipment_id)
);

CREATE INDEX recipe_equipment_equipment_id_idx ON recipe_equipment (equipment_id, recipe_id);
