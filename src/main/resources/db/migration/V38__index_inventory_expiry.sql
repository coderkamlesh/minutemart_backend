CREATE INDEX idx_inventory_batch_expiry
    ON inventory.inventory_batch (expiry_date, id)
    WHERE expiry_date IS NOT NULL;

CREATE INDEX idx_stock_expiry_candidates
    ON inventory.stock (batch_id, id)
    WHERE on_hand_quantity > reserved_quantity + blocked_quantity;
