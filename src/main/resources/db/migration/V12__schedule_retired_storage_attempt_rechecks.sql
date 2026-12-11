ALTER TABLE storage.retired_object_attempt ADD COLUMN next_check_at TIMESTAMP WITH TIME ZONE;
UPDATE storage.retired_object_attempt SET next_check_at = COALESCE(deleted_at, created_at);
ALTER TABLE storage.retired_object_attempt ALTER COLUMN next_check_at SET NOT NULL;
CREATE INDEX idx_storage_retired_object_attempt_next_check
    ON storage.retired_object_attempt (next_check_at);
