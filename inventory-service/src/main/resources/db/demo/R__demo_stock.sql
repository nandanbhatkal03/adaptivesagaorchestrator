-- Demo stock (TD-3), loaded only with the "demo" profile. Repeatable: re-applied when this file changes,
-- and it only tops up SKUs that are missing, so it never overwrites stock changed by Sagas.
INSERT INTO product_stock (sku, available, reserved) VALUES
    ('SKU-APPLE', 1000, 0),
    ('SKU-PEAR', 1000, 0),
    ('SKU-RARE', 2, 0)
ON CONFLICT (sku) DO NOTHING;
