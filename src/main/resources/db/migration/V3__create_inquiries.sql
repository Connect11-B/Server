CREATE TABLE IF NOT EXISTS inquiries (
    inquiry_id UUID PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES users (user_id),
    item_id BIGINT NOT NULL REFERENCES items (item_id),
    rental_id BIGINT,
    title VARCHAR(200),
    status VARCHAR(10) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED')),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_inquiries_author_created ON inquiries (author_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_inquiries_status_updated ON inquiries (status, updated_at DESC);

CREATE TABLE IF NOT EXISTS inquiry_messages (
    message_id BIGSERIAL PRIMARY KEY,
    inquiry_id UUID NOT NULL REFERENCES inquiries (inquiry_id),
    sender_id BIGINT NOT NULL REFERENCES users (user_id),
    content TEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_inquiry_messages_inquiry ON inquiry_messages (inquiry_id, message_id);
