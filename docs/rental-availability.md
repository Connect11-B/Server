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

신청 기간은 양 끝 날짜를 포함한다. 공개 상세의 `isRentable`은 오늘 기준이므로 신청 시 물품을 잠그고 요청 기간 전체를 다시 검사한다. 기간이 겹치거나 아직 반납되지 않은 물품은 `409`를 반환한다. 신청과 서명, 신청서 PDF를 함께 저장한 뒤 `201`과 `PENDING` 상태를 반환한다.

투명하거나 단색인 빈 캔버스는 거절한다. 서버는 PNG를 디코딩한 뒤 다시 인코딩해 메타데이터와 이미지 뒤에 덧붙인 데이터를 제거한다. 이미지 검사는 서명자의 신원이나 필적의 진위를 판정하지 않는다.

## 서명 파일 저장과 조회

- 서버가 검증한 PNG를 메모리에서 AES-256-GCM으로 암호화해 `FILE_STORAGE_DIR/signatures/{UUID}.enc`에 저장한다. 기본 저장 루트는 로컬에서 `./data/files`, 운영에서 `/var/lib/village/files`다.
- 같은 신청 트랜잭션에서 `stored_files`의 ID를 먼저 발급한다. 원본 형식은 `image/png`, 파일 유형은 `RENTAL_SIGNATURE`, 크기는 암호화된 파일 기준이다. `rentals.signature_file_id`는 해당 `file_id`를 한 번만 참조한다. 대여 응답에는 파일 ID와 경로를 포함하지 않는다.
- PDF와 서명은 같은 `DOCUMENT_ENCRYPTION_KEY`를 사용하며, 파일마다 별도 IV를 생성한다. 추가 인증 데이터에 파일 용도(`rental-signature` 또는 `rental-application`), 형식 버전과 서명 ID를 사용한다. 서로 다른 신청의 서명이나 같은 신청의 PDF로 파일을 바꾸면 복호화가 실패한다.
- 신청자와 관리자만 `GET /api/v1/rentals/{rentalId}/signature`로 서명을 조회할 수 있다. 응답은 `image/png`이며 `Cache-Control: no-store`를 적용한다. 다른 학생이 요청하거나 서명 파일이 없으면 `404`를 반환한다.
- 권한 확인 후 메모리에서 복호화한다. 서명 암호화 실패 시 `500 DOCUMENT_ENCRYPTION_FAILED`, 복호화 또는 인증 실패 시 `500 DOCUMENT_DECRYPTION_FAILED`를 반환한다. 암호화 파일은 검증에 실패해도 평문으로 다시 읽지 않는다.
- 공개 이미지 API는 `ITEM_IMAGE`만 조회한다. 서명 파일 ID로 요청하면 존재하지 않는 물품 이미지와 동일한 기본 이미지를 반환한다.
- 신청 트랜잭션이 롤백되면 저장한 파일을 삭제한다. 프로세스 강제 종료나 삭제 실패 시 파일이 남을 수 있으므로 복구할 때 `stored_files`와 대조한다. 저장 디렉터리를 웹 서버에 공개하지 않고 DB와 함께 백업한다.

### 기존 서명 PNG 이관

기본 설정에서는 새 서명부터 암호화한다. 기존 서명 중 DB의 파일 유형이 `RENTAL_SIGNATURE`이고 저장 파일명이 `.png`로 끝나는 건은 크기와 PNG 형식을 검증한 후 계속 읽을 수 있다. 조회 요청으로 저장 상태를 변경하지 않는다.

1. DB와 파일을 함께 백업하고 기존 PDF를 열 수 있는 `DOCUMENT_ENCRYPTION_KEY`가 설정됐는지 확인한다.
2. 점검 시간에 대여 요청을 중지하고 서버 한 대에만 시작 인자 `--app.files.migrate-rental-signatures=true`를 추가한다. 이관을 마친 서버는 실행을 계속한다.
3. 서버가 파일별로 암호화한 뒤 디스크에서 다시 읽어 복호화 결과가 원본과 일치하는지 검사한다. 기존 서명 ID를 유지한 채 파일명과 크기를 수정하고, DB 트랜잭션이 커밋된 후 원본 PNG를 삭제한다. 롤백 시 기존 PNG를 유지하고 새 암호문을 삭제한다.
4. 이관 완료 로그를 확인하고 아래 쿼리의 결과가 0인지 확인한다. 삭제 실패나 프로세스 중단으로 남은 PNG는 DB와 대조한다. 이관 중 실패한 경우 원인을 해결한 뒤 같은 옵션으로 다시 시작하면 미이관 건부터 처리한다.
5. 다음 기동부터 이관 옵션을 제거한다. 서명 조회와 기존 신청서 다운로드를 확인한 뒤 요청을 재개한다.

```sql
SELECT count(*) FROM stored_files
WHERE file_type = 'RENTAL_SIGNATURE' AND storage_filename LIKE '%.png';
```

## 기자재 대여 신청서 양식

신청서는 `src/main/resources/document/rental-application.pdf` 한 장을 사용한다. 원본의 안내문, 강조 표시, 표를 유지하고 대여일과 반납일에 인쇄된 연도만 비웠다. 날짜는 연도가 바뀌는 대여도 표현할 수 있도록 각각 연·월·일을 채운다.

| 양식 항목 | 신청 당시 기록 |
| --- | --- |
| 학년·반·번호 | 학번 네 자리의 첫 자리, 둘째 자리, 끝 두 자리. 예를 들어 `1208`은 1학년 2반 08번이다. |
| 이름 | `applicantName`을 사용한다. 이름 앞의 네 자리가 학번과 일치하면 이름만 표시한다. 학번이 없으면 이름 앞의 네 자리와 뒤의 이름을 구분할 수 있을 때만 학번으로 사용한다. 두 정보 모두에서 학번을 확인할 수 없으면 학년·반·번호를 비운다. |
| 대여일시·반납일시 | `desiredPickupDate`와 `expectedReturnDate`를 사용한다. 실제 지급·반납 시각으로 덮어쓰지 않는다. |
| 대여물품·사유 | `itemName`, `assetCode`와 `purpose`를 기입한다. |
| 서명 | 해당 신청에 사용한 PNG를 가로세로 비율을 유지해 서명 칸에 배치한다. |
| 비고 | 신청일과 두 날짜가 신청 당시의 예정일이라는 안내를 표시한다. |

물품명과 사유가 길면 아래 행을 이어서 사용한다. 이름 칸에 다 들어가지 않는 긴 이름은 비고에 기재한다.

### 신청서 글꼴

서버는 `src/main/resources/document/fonts/`의 두 글꼴과 공통 라이선스(`OFL.txt`)를 JAR에 함께 포함한다. 운영 서버와 Docker 컨테이너에 글꼴을 설치하거나 별도 경로를 설정할 필요가 없다.

| 파일 | 적용 위치 |
| --- | --- |
| `NanumMyeongjo-Regular.ttf` (나눔명조) | 학년, 반, 번호, 이름, 대여일과 반납일의 숫자 |
| `NanumGothic-Regular.ttf` (나눔고딕) | 물품명, 관리 번호, 사유, 비고 |

원본 양식의 고정 문구와 표는 그대로 유지한다. PDFBox가 새로 작성한 글자를 PDF에 포함하므로 내려받은 기기에도 글꼴을 설치할 필요가 없다. 이미 저장된 신청서는 다시 생성하지 않는다.

### 문서와 서명 암호화 키 설정

서버를 시작하기 전에 환경별로 `openssl rand -base64 32`를 한 번 실행해 발급한 값을 `DOCUMENT_ENCRYPTION_KEY`에 설정한다. 로컬은 Git에서 제외된 `.env`, 운영은 서버의 비밀 설정을 사용한다. JWT나 인증 코드용 키와 분리한다. 키가 비어 있거나 Base64 디코딩 결과가 32바이트가 아니면 서버가 시작되지 않는다.

같은 저장소를 사용하는 모든 서버와 재배포 환경에 같은 키를 설정한다. DB 및 파일 백업과 별도로 키를 안전하게 보관한다. 현재는 키 하나를 사용하므로 키를 바꾸려면 기존 문서와 서명을 이전 키로 복호화해 새 키로 다시 암호화하는 이관이 필요하다. 기존 키를 잃으면 해당 키로 저장한 원본은 복구할 수 없다.

### 저장과 다운로드

- 신청할 때 검증한 PNG를 서명 파일과 PDF 양쪽에 사용한다. 서버는 작성한 PDF를 메모리에서 AES-256-GCM으로 암호화하고 `FILE_STORAGE_DIR/applications/{UUID}.enc`에 저장한다. 공개 물품 이미지는 PNG 그대로 저장한다.
- 저장 파일은 버전 1바이트, 매번 새로 생성하는 IV 12바이트, 암호문, 인증 태그 16바이트로 구성한다. 추가 인증 데이터에 버전과 신청별 고유한 `signature_file_id`를 포함한다. 복원할 때 DB의 서명 ID도 유지해야 한다.
- `stored_files`에는 `RENTAL_APPLICATION` 유형, 다운로드용 원본 형식 `application/pdf`, 암호화 파일명과 실제 저장 크기를 기록한다. `rentals.application_file_id`가 해당 파일을 참조한다.
- 신청자 본인과 관리자는 `GET /api/v1/rentals/{rentalId}/application.pdf`로 신청 당시의 문서를 받는다. 성공 시 `200`, `application/pdf`, `Cache-Control: no-store`와 함께 `rental-{rentalId}-application.pdf`를 첨부 파일로 반환한다. 미인증은 `401`, 다른 학생의 신청이나 존재하지 않는 신청은 `404`로 처리한다.
- 권한을 확인한 뒤 메모리에서 복호화와 무결성 검증을 마친 일반 PDF를 반환한다. 다운로드한 파일에는 열람 비밀번호가 없다. 다른 문서로 바뀌었거나 손상된 파일 또는 잘못된 키로 복호화를 시도하면 `500 DOCUMENT_DECRYPTION_FAILED`를 반환한다. 실패한 파일을 평문으로 해석하거나 재생성하지 않는다.
- 신청서 ID가 없는 V10 이전 신청은 저장된 신청 정보와 서명으로 요청마다 메모리에서 PDF를 만들어 반환한다. DB와 파일은 수정하지 않는다. 이미 연결한 파일이 없거나 유형이 맞지 않으면 `404 FILE_NOT_FOUND`를 반환한다. 개발 중 저장한 평문 `.pdf`가 DB에 연결된 환경은 배포 전에 별도 이관이 필요하다.
- 암호화에 실패하면 `500 DOCUMENT_ENCRYPTION_FAILED`를 반환하고 신청과 새로 저장한 서명을 함께 롤백한다.
- 신청서에 글꼴이 지원하지 않는 문자가 들어 있으면 `400 DOCUMENT_UNSUPPORTED_CHARACTER`, PDF 생성 실패 시 `500 DOCUMENT_GENERATION_FAILED`, 파일 저장 실패 시 `500 FILE_STORAGE_FAILED`를 반환한다. 신청 실패 시 DB 변경을 롤백하고 새로 저장한 서명과 PDF를 삭제한다.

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
이미 V9까지 적용했다면 V10만 실행한다.

1. `V2__extend_items.sql`로 물품 정보를 확장한다.
2. `V3__create_inquiries.sql`로 문의 테이블을 만든다.
3. `V4__create_stored_files.sql`로 파일 메타데이터 테이블을 만든다.
4. `V5__create_item_operation_status_histories.sql`로 물품 상태 이력을 만든다.
5. `V6__create_rentals.sql`로 대여 가능 기간을 관리할 테이블을 만든다.
6. `V7__allow_null_student_number.sql`로 학번 없이 회원가입할 수 있도록 한다.
7. `V8__rental_applications.sql`로 신청자 정보와 서명 파일 참조를 추가한다.
8. `V9__allow_null_rental_student_number.sql`로 `chk_rental_application`에서 학번 필수 조건만 제거한다.
9. `V10__rental_application_file.sql`로 대여 신청서 PDF의 파일 참조를 추가한다. 기존 신청에는 이 값을 비워 둔다.

기존 V6 대여 행은 기간 충돌 판정에 계속 사용한다. 신청자가 없는 과거 행은 신청 목록과 상태 변경 대상에서 제외한다. 기존 행의 소유자와 신청 내용을 복구할 때는 실제 기록을 확인해야 한다. 이관을 완료한 뒤 `chk_rental_application` 제약의 유효성을 검증할 수 있다.
