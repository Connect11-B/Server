-- 기존 신청은 저장해 둔 신청 정보와 서명으로 조회 시 문서를 생성한다.
ALTER TABLE rentals
    ADD COLUMN application_file_id BIGINT UNIQUE REFERENCES stored_files(file_id);
