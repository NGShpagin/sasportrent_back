CREATE INDEX promocodes_active_updated_idx ON promocodes (updated_at DESC, id DESC)
    WHERE deleted_at IS NULL;
