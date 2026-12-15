ALTER TABLE catalog.product_sku
    ADD COLUMN pack_length_cm NUMERIC(8, 3),
    ADD COLUMN pack_width_cm NUMERIC(8, 3),
    ADD COLUMN pack_height_cm NUMERIC(8, 3),
    ADD CONSTRAINT chk_sku_pack_dimensions CHECK (
        (pack_length_cm IS NULL AND pack_width_cm IS NULL AND pack_height_cm IS NULL)
        OR (pack_length_cm IS NOT NULL AND pack_width_cm IS NOT NULL AND pack_height_cm IS NOT NULL
            AND pack_length_cm > 0 AND pack_width_cm > 0 AND pack_height_cm > 0)
    );
