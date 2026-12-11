-- Local training data only. Remove this migration before a first production deployment.
INSERT INTO products (sku, name, total_stock, available_stock) VALUES
('SKU-001', 'Laptop', 100, 100),
('SKU-002', 'Keyboard', 25, 25),
('SKU-003', 'Monitor', 1, 1),
('SKU-004', 'Mouse', 0, 0);
