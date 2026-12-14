CREATE INDEX balance_history_user_created_idx
    ON balance_history (user_id, created_at DESC, operation_id DESC);

CREATE INDEX users_active_updated_idx ON users (updated_at DESC, id DESC)
    WHERE deleted_at IS NULL;
