CREATE TABLE IF NOT EXISTS item_operation_status_histories (
    history_id BIGSERIAL PRIMARY KEY,
    item_id BIGINT NOT NULL REFERENCES items (item_id) ON DELETE CASCADE,
    changed_by BIGINT NOT NULL REFERENCES users (user_id),
    previous_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    changed_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_item_status_histories_item_id
    ON item_operation_status_histories (item_id, history_id DESC);
