-- V5: Lưu danh sách nhiều khối lượng (g) ngăn cách bởi dấu phẩy (VD: "907, 2270")
ALTER TABLE products
    ADD COLUMN IF NOT EXISTS weights VARCHAR(500);

UPDATE products
SET weights = CAST(weight_grams AS VARCHAR)
WHERE weight_grams IS NOT NULL AND (weights IS NULL OR weights = '');
