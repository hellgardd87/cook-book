CREATE TABLE cooking_plan (
    recipe_id INT PRIMARY KEY REFERENCES recipes(id) ON DELETE CASCADE,
    servings NUMERIC NOT NULL CHECK (servings > 0 AND servings < 'Infinity'::NUMERIC),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
