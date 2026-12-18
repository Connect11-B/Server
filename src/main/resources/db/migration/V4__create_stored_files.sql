CREATE TABLE IF NOT EXISTS stored_files (
    file_id BIGSERIAL PRIMARY KEY,
    file_type VARCHAR(20) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_filename VARCHAR(40) NOT NULL UNIQUE,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL
);
