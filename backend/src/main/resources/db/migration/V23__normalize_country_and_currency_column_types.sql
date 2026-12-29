ALTER TABLE addresses
    ALTER COLUMN country TYPE VARCHAR(2);

ALTER TABLE products
    ALTER COLUMN currency TYPE VARCHAR(3);

ALTER TABLE orders
    ALTER COLUMN currency TYPE VARCHAR(3);

ALTER TABLE shopping_budgets
    ALTER COLUMN currency TYPE VARCHAR(3);

ALTER TABLE product_price_history
    ALTER COLUMN currency TYPE VARCHAR(3);

ALTER TABLE price_alerts
    ALTER COLUMN currency TYPE VARCHAR(3);
