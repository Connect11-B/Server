-- V7부터 학번 없이 가입할 수 있다. V6의 과거 대여 행을 보존하기 위해 NOT VALID를 유지한다.
ALTER TABLE rentals
    DROP CONSTRAINT chk_rental_application,
    ADD CONSTRAINT chk_rental_application CHECK (
        user_id IS NOT NULL AND signature_file_id IS NOT NULL
        AND applicant_name IS NOT NULL
        AND item_name IS NOT NULL AND asset_code IS NOT NULL AND created_at IS NOT NULL
        AND purpose IS NOT NULL AND length(trim(purpose)) > 0
        AND desired_pickup_date < expected_return_date
    ) NOT VALID;
