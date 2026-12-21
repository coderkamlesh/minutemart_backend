ALTER TABLE inventory.stock_location
    DROP CONSTRAINT chk_stock_location_type,
    ADD CONSTRAINT chk_stock_location_type CHECK (location_type IN ('WAREHOUSE', 'STORE'));

ALTER TABLE inventory.stock_movement
    DROP CONSTRAINT chk_stock_movement_type,
    ADD CONSTRAINT chk_stock_movement_type CHECK (
        (movement_type = 'PUTAWAY' AND reference_type = 'PUTAWAY_ITEM')
        OR (movement_type = 'TRANSFER_OUT' AND reference_type = 'TRANSFER_DISPATCH_ITEM')
        OR (movement_type = 'TRANSFER_IN' AND reference_type = 'TRANSFER_RECEIPT_ITEM')
    );
