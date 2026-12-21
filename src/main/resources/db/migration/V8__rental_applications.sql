-- V6에서 생성된 가용성 확인용 행에는 신청자와 서명을 추정해 채우지 않는다.
-- NOT VALID는 기존 행을 보존하면서 새 신청에는 필수 항목을 강제한다.
ALTER TABLE rentals
    ADD COLUMN user_id BIGINT REFERENCES users(user_id),
    ADD COLUMN signature_file_id BIGINT UNIQUE REFERENCES stored_files(file_id),
    ADD COLUMN applicant_name VARCHAR(50),
    ADD COLUMN student_number VARCHAR(20),
    ADD COLUMN item_name VARCHAR(255),
    ADD COLUMN asset_code VARCHAR(255),
    ADD COLUMN purpose VARCHAR(500),
    ADD COLUMN created_at TIMESTAMP(6),
    ADD COLUMN rejection_reason VARCHAR(500),
    ADD COLUMN actual_checkout_at TIMESTAMP(6),
    ADD CONSTRAINT chk_rental_application CHECK (
        user_id IS NOT NULL AND signature_file_id IS NOT NULL
        AND applicant_name IS NOT NULL AND student_number IS NOT NULL
        AND item_name IS NOT NULL AND asset_code IS NOT NULL AND created_at IS NOT NULL
        AND purpose IS NOT NULL AND length(trim(purpose)) > 0
        AND desired_pickup_date < expected_return_date
    ) NOT VALID;

CREATE INDEX idx_rentals_user_created ON rentals (user_id, created_at DESC, rental_id DESC);
CREATE INDEX idx_rentals_created ON rentals (created_at DESC, rental_id DESC);
