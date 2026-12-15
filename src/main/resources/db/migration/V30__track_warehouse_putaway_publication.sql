ALTER TABLE warehouse.putaway
    ADD COLUMN handover_published_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_putaway_unpublished ON warehouse.putaway (completed_at, id)
    WHERE handover_published_at IS NULL;
