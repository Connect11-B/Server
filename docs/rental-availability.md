# Rental availability

`GET /api/v1/items/{itemId}` reports whether an active item is available today in Asia/Seoul; the endpoint has no requested-period input.

- `PENDING` and `APPROVED` rentals block every calendar day from `desired_pickup_date` through `expected_return_date`, inclusive.
- `RENTED` blocks availability until its status changes to `RETURNED`, including when the expected return date has passed.
- `RETURNED`, `REJECTED`, and `CANCELLED` rentals do not block availability.
- An item is rentable only when its operation status is `ACTIVE` and no blocking rental applies.
- A rental period must have `desired_pickup_date <= expected_return_date`.

## 대여 신청과 서명

`POST /api/v1/rentals`에 학생의 Bearer 토큰과 `multipart/form-data`를 전송한다.
신청자 정보는 로그인한 학생의 계정에서 가져온다. 신청 당시의 이름, 물품명, 관리번호를 보존한다.
학번이 없는 학생도 신청할 수 있다. 신청 당시 계정에 학번이 있으면 함께 보존하고, 없으면 `NULL`로 저장한다.

| 필드 | 필수 입력 |
| --- | --- |
| `itemId` | 운영 상태가 `ACTIVE`인 물품의 양수 ID |
| `desiredPickupDate` | 한국 시간 기준 오늘부터 선택 가능한 수령일, YYYY-MM-DD |
| `expectedReturnDate` | 수령일 다음 날부터 선택 가능한 반납일, YYYY-MM-DD |
| `purpose` | 공백만 입력할 수 없는 사용 목적, 최대 500자 |
| `signature` | 손서명 PNG 파일, 1 MiB 이하, 가로와 세로 각 2048px 이하 |

신청 기간은 양 끝 날짜를 포함한다. 공개 상세의 `isRentable`은 오늘 기준이므로 신청 시 물품을 잠그고 요청 기간 전체를 다시 검사한다. 기간이 겹치거나 아직 반납되지 않은 물품은 `409`를 반환한다. 신청과 서명을 함께 저장한 뒤 `201`과 `PENDING` 상태를 반환한다.

투명하거나 단색인 빈 캔버스는 거절한다. 서버는 PNG를 디코딩한 뒤 다시 인코딩해 메타데이터와 이미지 뒤에 덧붙인 데이터를 제거한다. 이미지 검사는 서명자의 신원이나 필적의 진위를 판정하지 않는다.

## 서명 파일 저장과 조회

- `file` 도메인이 `FILE_STORAGE_DIR` 아래 `signatures/{UUID}.png`에 파일을 저장한다. 기본 저장 루트는 로컬에서 `./data/files`, 운영에서 `/var/lib/village/files`다.
- `stored_files`에 `RENTAL_SIGNATURE` 유형과 저장 파일명, 크기 등을 기록한다. `rentals.signature_file_id`는 해당 `file_id`를 한 번만 참조한다. 대여 응답에는 파일 ID와 경로를 포함하지 않는다.
- 신청자와 관리자만 `GET /api/v1/rentals/{rentalId}/signature`로 서명을 조회할 수 있다. 응답은 `image/png`이며 `Cache-Control: no-store`를 적용한다. 다른 학생이 요청하거나 서명 파일이 없으면 `404`를 반환한다.
- 공개 이미지 API는 `ITEM_IMAGE`만 조회한다. 서명 파일 ID로 요청하면 존재하지 않는 물품 이미지와 동일한 기본 이미지를 반환한다.
- 신청 트랜잭션이 롤백되면 저장한 파일을 삭제한다. 프로세스 강제 종료나 삭제 실패 시 파일이 남을 수 있으므로 복구할 때 `stored_files`와 대조한다. 저장 디렉터리를 웹 서버에 공개하지 않고 DB와 함께 백업한다.

## 신청 상태 처리

| 권한 | 요청 | 처리 |
| --- | --- | --- |
| 학생 | `GET /api/v1/rentals/me`, `GET /api/v1/rentals/me/{rentalId}` | 본인 신청 목록과 상세 조회 |
| 학생 | `POST /api/v1/rentals/{rentalId}/cancel` | 승인 대기 중인 본인 신청 취소 |
| 관리자 | `GET /api/v1/admin/rentals`, `GET /api/v1/admin/rentals/{rentalId}` | 전체 신청 목록과 상세 조회 |
| 관리자 | `POST /api/v1/admin/rentals/{rentalId}/approve` | 승인 대기 중인 신청 승인 |
| 관리자 | `POST /api/v1/admin/rentals/{rentalId}/reject` | 승인 대기 중인 신청 반려, JSON 본문에 `reason` 필수 |
| 관리자 | `POST /api/v1/admin/rentals/{rentalId}/checkout` | 승인된 신청의 수령일부터 반납 예정일까지 지급 처리 |
| 관리자 | `POST /api/v1/admin/rentals/{rentalId}/return` | 대여 중인 물품의 실제 반납 시각 기록 |

목록은 신청 시각과 ID 내림차순으로 정렬한다. `status`로 필터링할 수 있고, `page`는 0부터 시작하며 `size`의 기본값은 20, 허용 범위는 1~100이다.

## PostgreSQL 적용 순서

운영 서버는 시작 시 스키마를 검증한다. `users`와 `items` 테이블을 준비한 뒤 배포 전에 미적용 SQL을 아래 순서대로 수동 실행한다.
이미 V8까지 적용했다면 V9만 실행한다.

1. `V2__extend_items.sql`로 물품 정보를 확장한다.
2. `V3__create_inquiries.sql`로 문의 테이블을 만든다.
3. `V4__create_stored_files.sql`로 파일 메타데이터 테이블을 만든다.
4. `V5__create_item_operation_status_histories.sql`로 물품 상태 이력을 만든다.
5. `V6__create_rentals.sql`로 대여 가능 기간을 관리할 테이블을 만든다.
6. `V7__allow_null_student_number.sql`로 학번 없이 회원가입할 수 있도록 한다.
7. `V8__rental_applications.sql`로 신청자 정보와 서명 파일 참조를 추가한다.
8. `V9__allow_null_rental_student_number.sql`로 `chk_rental_application`에서 학번 필수 조건만 제거한다.

기존 V6 대여 행은 기간 충돌 판정에 계속 사용한다. 신청자가 없는 과거 행은 신청 목록과 상태 변경 대상에서 제외한다. 기존 행의 소유자와 신청 내용을 복구할 때는 실제 기록을 확인해야 한다. 이관을 완료한 뒤 `chk_rental_application` 제약의 유효성을 검증할 수 있다.
