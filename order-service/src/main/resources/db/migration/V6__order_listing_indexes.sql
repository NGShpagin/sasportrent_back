-- The web client requests created_at, while the API defaults to updated_at.
-- The same indexes serve ASC scans by walking the B-tree backwards.
CREATE INDEX orders_user_created_idx ON orders (user_id, created_at DESC, id DESC);
CREATE INDEX orders_created_idx ON orders (created_at DESC, id DESC);
CREATE INDEX orders_user_updated_idx ON orders (user_id, updated_at DESC, id DESC);
CREATE INDEX orders_updated_idx ON orders (updated_at DESC, id DESC);

-- Count active orders for a user, including requests with multiple statuses.
CREATE INDEX orders_user_status_idx ON orders (user_id, order_status);
