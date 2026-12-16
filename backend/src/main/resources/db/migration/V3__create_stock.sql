CREATE TABLE stock (
    product_id INT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    amount NUMERIC CHECK (amount >= 0),
    unit VARCHAR(8) CHECK (unit IN ('G', 'KG', 'ML', 'L', 'PCS')),
    always_at_home BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK ((amount IS NULL) = (unit IS NULL))
);
