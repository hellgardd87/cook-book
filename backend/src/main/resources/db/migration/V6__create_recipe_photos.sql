CREATE TABLE recipe_photos (
    recipe_id INT PRIMARY KEY REFERENCES recipes(id) ON DELETE CASCADE,
    content_type VARCHAR(32) NOT NULL CHECK (content_type IN ('image/jpeg', 'image/png')),
    data BYTEA NOT NULL CHECK (octet_length(data) BETWEEN 1 AND 5242880)
);
