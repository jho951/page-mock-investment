# Payment Ledger & Settlement Platform

멱등성과 정합성을 고려한 결제·정산 백엔드 시스템 구현 기준 문서입니다.

이 문서는 `REQUIREMENT.md` 의 내용을 실제 개발 기준으로 재구성한 것입니다. 원문에는 제안, 대안, 설명성 문장이 섞여 있으므로 여기서는 `반드시 구현할 요구사항`, `권장 설계`, `미정이지만 필요한 보완안`을 분리합니다.

## 1. 목표

이 프로젝트의 1차 목표는 아래 기능을 가진 백엔드 시스템을 만드는 것입니다.

- 결제 요청 처리
- 결제 승인 상태 관리
- 결제 취소 및 환불
- 판매자 정산
- 내부 원장 기록
- 외부 PG 거래내역 대사
- 중복 요청 방지
- 장애 발생 시 retry 및 보상 처리
- 관리자 거래 조회
- 감사 로그

## 2. 범위

### In Scope

- `Idempotency-Key` 기반 멱등 결제 API
- 결제 상태 머신
- Double-entry 스타일 원장 기록
- 일별 판매자 정산
- 외부 PG CSV 업로드 기반 대사
- 감사 로그
- 관리자 조회 API
- 외부 PG timeout 및 retry 대응

### Out of Scope For Phase 1

- 실제 은행 이체
- 멀티 서비스 배포 분리
- 고급 인증 체계 전체 구현
- 실 PG 연동 고도화

Phase 1에서는 외부 PG를 mock 또는 adapter 인터페이스 수준으로 두고, 내부 정합성과 상태 관리에 집중한다.

## 3. 아키텍처 방향

현재 저장소는 `payment-service` 하나로 시작하지만, 구조는 모듈러 모놀리스로 설계한다. 이후 아래 경계를 기준으로 서비스 분리가 가능해야 한다.

- `payment`: 결제 요청, 승인, 취소, 환불, 상태 전이
- `ledger`: 원장 계정, 분개, reversal
- `settlement`: 정산 계산, 지급 상태 관리
- `reconciliation`: 외부 PG 파일 업로드, 내부 데이터 비교
- `merchant`: 판매자 기본 정보와 정산 대상 조회
- `audit`: 감사 로그
- `admin`: 관리자 조회 API
- `common`: 공통 예외, 시간, 식별자, 이벤트, 락, idempotency

현재 구현 package root는 `com.paymentservice` 이며 실제 패키지는 아래 형태를 권장한다.

```text
com.paymentservice
  payment
  ledger
  settlement
  reconciliation
  merchant
  audit
  admin
  common
```

## 4. 결제 도메인 규칙

### 4.1 결제 요청 API

서비스 구현 기준:

- upstream 엔드포인트: `POST /payments`
- public route는 Gateway가 `/v1/payments` 로 매핑
- 헤더: `Idempotency-Key`
- 요청 본문: `merchantId`, `orderId`, `amount`, `currency`, `paymentMethodToken`
- 같은 `Idempotency-Key` 와 같은 본문이면 기존 응답 반환
- 같은 `Idempotency-Key` 와 다른 본문이면 `409 Conflict`
- `paymentMethodToken` 만 사용하고 민감 결제정보 원문은 저장하지 않는다.

예시 요청:

```http
POST /payments
Idempotency-Key: pay_20260505_001
Content-Type: application/json

{
  "merchantId": "merchant_001",
  "orderId": "order_001",
  "amount": 30000,
  "currency": "KRW",
  "paymentMethodToken": "tok_abc123"
}
```

예시 응답:

```json
{
  "paymentId": "pay_001",
  "status": "AUTHORIZED",
  "amount": 30000,
  "approvedAt": "2026-05-05T12:00:00Z"
}
```

### 4.2 상태 모델

필수 상태:

- `READY`
- `AUTHORIZING`
- `AUTHORIZED`
- `CAPTURED`
- `CANCELED`
- `REFUNDED`
- `FAILED`

허용 전이:

| From | To | 설명 |
| --- | --- | --- |
| `READY` | `AUTHORIZING` | 결제 승인 시작 |
| `AUTHORIZING` | `AUTHORIZED` | 승인 성공 |
| `AUTHORIZING` | `FAILED` | 승인 실패 |
| `AUTHORIZED` | `CAPTURED` | 매입 완료 |
| `AUTHORIZED` | `CANCELED` | 승인 취소 |
| `CAPTURED` | `REFUNDED` | 환불 완료 |

주의:

- 허용되지 않은 상태 전이는 `409 Conflict` 또는 `422 Unprocessable Entity` 로 차단한다.
- 상태 전이는 반드시 audit log 와 함께 남긴다.

### 4.3 미정이지만 구현에 필요한 보완 API 제안

원문에는 취소, 환불, 캡처의 세부 API가 없으므로 아래처럼 보완하는 것을 권장한다.

- `POST /payments/{paymentId}/capture`
- `POST /payments/{paymentId}/cancel`
- `POST /payments/{paymentId}/refunds`
- `GET /payments/{paymentId}`
- `GET /payments?merchantId=&orderId=&status=`

이 보완안은 원문의 기능 범위를 구체화한 제안이다.

### 4.4 권장 결제 테이블

#### `payments`

| Column | 설명 |
| --- | --- |
| `id` | 결제 ID |
| `merchant_id` | 판매자 ID |
| `order_id` | 주문 ID |
| `amount` | 결제 금액 |
| `currency` | 통화 |
| `payment_method_token` | 결제수단 토큰 또는 토큰 참조값 |
| `status` | 결제 상태 |
| `approved_at` | 승인 시각 |
| `captured_at` | 매입 시각 |
| `canceled_at` | 취소 시각 |
| `refunded_at` | 환불 완료 시각 |
| `failure_code` | 실패 코드 |
| `failure_reason` | 실패 사유 |
| `created_at` | 생성 시각 |
| `updated_at` | 수정 시각 |

#### `payment_events`

| Column | 설명 |
| --- | --- |
| `id` | 이벤트 ID |
| `payment_id` | 결제 ID |
| `event_type` | `CREATED` / `AUTHORIZED` / `CAPTURED` / `CANCELED` / `REFUNDED` / `FAILED` |
| `from_status` | 이전 상태 |
| `to_status` | 이후 상태 |
| `payload` | 외부 응답 또는 부가 정보 |
| `created_at` | 생성 시각 |

## 5. Idempotency 정책

`Idempotency-Key` 는 단순 중복 방지가 아니라 "같은 요청은 같은 결과를 돌려주는 계약"으로 본다.

권장 저장 항목:

| Column | 설명 |
| --- | --- |
| `idempotency_key` | 클라이언트가 보낸 키 |
| `request_hash` | 요청 body canonical hash |
| `resource_type` | 예: `PAYMENT` |
| `resource_id` | 생성된 payment id |
| `response_status` | 최초 처리 시 HTTP status |
| `response_body` | 최초 응답 payload snapshot |
| `created_at` | 생성 시각 |

처리 규칙:

1. 요청 수신 시 `Idempotency-Key` 유효성 검사
2. 동일 key 존재 여부 조회
3. 없으면 lock 획득 후 신규 처리
4. 있으면 `request_hash` 비교
5. hash 일치 시 저장된 응답 반환
6. hash 불일치 시 `409 Conflict`

## 6. 원장 설계

원장은 이 시스템의 핵심 정합성 계층이다.

필수 원칙:

- 모든 돈의 이동은 ledger entry 로 기록한다.
- 총 `DEBIT` 과 총 `CREDIT` 은 항상 같아야 한다.
- 기존 entry 는 수정하지 않는다.
- 정정은 reversal entry 로만 수행한다.

### 6.1 `ledger_entries`

| Column | 설명 |
| --- | --- |
| `id` | 원장 ID |
| `transaction_id` | 거래 ID |
| `account_id` | 계정 ID |
| `direction` | `DEBIT` / `CREDIT` |
| `amount` | 금액 |
| `currency` | 통화 |
| `reason` | `PAYMENT` / `REFUND` / `SETTLEMENT` |
| `created_at` | 생성 시각 |

### 6.2 권장 보완 컬럼

원장 운영성과 추적성을 위해 아래 컬럼을 추가하는 것을 권장한다.

- `entry_group_id`: 한 거래에서 생성된 분개 묶음 식별자
- `reference_type`: `PAYMENT`, `REFUND`, `SETTLEMENT`
- `reference_id`: 실제 도메인 객체 ID
- `reversal_of_entry_id`: reversal 대상 entry

### 6.3 예시 분개

결제 승인 성공 시:

- 고객 미수금 계정 `DEBIT`
- 판매대금 예수금 계정 `CREDIT`

환불 시:

- 판매대금 예수금 계정 `DEBIT`
- 고객 환불채무 계정 `CREDIT`

정산 시:

- 판매대금 예수금 계정 `DEBIT`
- 판매자 지급대기금 계정 `CREDIT`

## 7. 정산 설계

필수 API:

- upstream: `POST /settlements/daily`
- upstream: `GET /settlements?merchantId=merchant_001`
- public route는 Gateway가 `/v1/settlements/**` 로 매핑

정산 금액 산식:

```text
정산 금액 = 판매 금액 - 수수료 - 환불 금액 - 보류 금액
```

정산 상태:

- `CALCULATED`
- `PENDING_PAYOUT`
- `PAID`
- `FAILED`

권장 테이블:

### 7.1 `settlements`

| Column | 설명 |
| --- | --- |
| `id` | 정산 ID |
| `merchant_id` | 판매자 ID |
| `settlement_date` | 정산 기준 일자 |
| `gross_amount` | 총 판매 금액 |
| `fee_amount` | 수수료 |
| `refund_amount` | 환불 금액 |
| `hold_amount` | 보류 금액 |
| `net_amount` | 최종 정산 금액 |
| `status` | 정산 상태 |
| `created_at` | 생성 시각 |
| `updated_at` | 수정 시각 |

### 7.2 `settlement_items`

| Column | 설명 |
| --- | --- |
| `id` | 항목 ID |
| `settlement_id` | 정산 ID |
| `payment_id` | 결제 ID |
| `amount` | 반영 금액 |
| `item_type` | `SALE` / `FEE` / `REFUND` / `HOLD` |

## 8. 대사 설계

필수 API:

- upstream: `POST /reconciliations/files`
- public route는 Gateway가 `/v1/reconciliations/files` 로 매핑

필수 결과 상태:

- `MATCHED`
- `MISSING_INTERNAL`
- `MISSING_EXTERNAL`
- `AMOUNT_MISMATCH`
- `STATUS_MISMATCH`

핵심 동작:

- 외부 PG CSV 업로드
- 파일 파싱
- 외부 거래와 내부 `payment` 및 `ledger` 데이터 비교
- 누락, 금액 불일치, 상태 불일치 탐지

권장 테이블:

### 8.1 `reconciliation_files`

| Column | 설명 |
| --- | --- |
| `id` | 파일 ID |
| `file_name` | 업로드 파일명 |
| `uploaded_at` | 업로드 시각 |
| `uploaded_by` | 업로드 사용자 |
| `status` | `UPLOADED` / `PROCESSING` / `COMPLETED` / `FAILED` |

### 8.2 `reconciliation_results`

| Column | 설명 |
| --- | --- |
| `id` | 결과 ID |
| `file_id` | 파일 ID |
| `external_transaction_id` | 외부 거래 ID |
| `internal_payment_id` | 내부 결제 ID |
| `result_type` | 대사 결과 |
| `external_amount` | 외부 금액 |
| `internal_amount` | 내부 금액 |
| `external_status` | 외부 상태 |
| `internal_status` | 내부 상태 |
| `created_at` | 생성 시각 |

## 9. 운영 요구사항

### 9.1 Retry

필수 구현 포인트:

- 외부 PG timeout 발생 시 재시도 가능해야 한다.
- 재시도 중에도 같은 결제가 중복 승인되지 않아야 한다.
- retry 는 idempotency 와 함께 설계해야 한다.

권장 방향:

- 외부 호출 전 `AUTHORIZING` 상태 반영
- timeout 시 즉시 `FAILED` 로 단정하지 않고 retry 정책 적용
- retry 한도 초과 시 `FAILED`
- 결과 불명 시 reconciliation 또는 보상 처리 대상으로 적재

### 9.2 보상 처리

원문에는 상세 보상 규칙이 없으므로 아래를 최소 기준으로 둔다.

- PG 승인 성공, 내부 원장 기록 실패: 재처리 또는 reversal 기반 보상 필요
- PG 응답 불명, 내부는 진행 중 상태: 후속 조회 또는 대사 대상 등록
- 정산 생성 실패: 부분 생성 금지, 한 batch 는 원자적으로 처리

### 9.3 감사 로그

감사 로그는 최소 아래 이벤트를 남긴다.

- 결제 생성
- 결제 상태 변경
- 취소
- 환불
- 정산 생성
- 정산 상태 변경
- 대사 파일 업로드
- 대사 결과 확정
- 관리자 조회 요청

권장 테이블:

| Column | 설명 |
| --- | --- |
| `id` | 로그 ID |
| `actor_type` | `SYSTEM` / `ADMIN` / `MERCHANT` |
| `actor_id` | 수행 주체 |
| `action` | 수행 액션 |
| `target_type` | 대상 종류 |
| `target_id` | 대상 ID |
| `metadata` | 추가 정보 JSON |
| `created_at` | 생성 시각 |

### 9.4 관리자 조회

최소 조회 대상:

- 결제 목록 및 상세
- 정산 목록 및 상세
- 대사 결과 목록
- 감사 로그 조회

권장 API:

- upstream: `GET /admin/payments`
- upstream: `GET /admin/payments/{paymentId}`
- upstream: `GET /admin/settlements`
- upstream: `GET /admin/reconciliations/results`
- upstream: `GET /admin/audit-logs`

## 10. 권장 도메인 테이블 요약

아래 테이블을 1차 구현 대상으로 본다.

- `payments`
- `payment_events`
- `idempotency_keys`
- `ledger_entries`
- `settlements`
- `settlement_items`
- `reconciliation_files`
- `reconciliation_results`
- `audit_logs`
- `merchants`

### 10.1 ERD 초안

```mermaid
erDiagram
    MERCHANT ||--o{ PAYMENT : owns
    PAYMENT ||--o{ PAYMENT_EVENT : emits
    PAYMENT ||--|| IDEMPOTENCY_KEY : created_by
    PAYMENT ||--o{ LEDGER_ENTRY : posts
    MERCHANT ||--o{ SETTLEMENT : receives
    SETTLEMENT ||--o{ SETTLEMENT_ITEM : contains
    PAYMENT ||--o{ SETTLEMENT_ITEM : contributes
    RECONCILIATION_FILE ||--o{ RECONCILIATION_RESULT : produces
    PAYMENT ||--o{ RECONCILIATION_RESULT : compared_with
```

## 11. 구현 체크리스트

### Phase 1. 기본 골격

- Spring Boot 기본 패키지 구조 분리
- 공통 예외 응답 포맷 정의
- 시간 및 ID 생성 전략 정의
- DB 마이그레이션 도입

### Phase 2. 결제와 멱등성

- `POST /payments` 구현
- `Idempotency-Key` 저장 및 hash 비교 구현
- 결제 상태 머신 적용
- 중복 요청 및 경쟁 상태 테스트 작성

### Phase 3. 원장

- `ledger_entries` 저장 구조 구현
- 분개 합계 검증 로직 구현
- reversal entry 처리 구현
- 결제, 환불, 정산 흐름에서 원장 연동

### Phase 4. 취소, 환불, 캡처

- 결제 캡처 API 구현
- 승인 취소 API 구현
- 환불 API 구현
- 허용되지 않은 상태 전이 차단

### Phase 5. 정산

- 일별 정산 batch 구현
- 정산 산식 검증 테스트 작성
- 정산 상태 전이 구현
- 판매자별 조회 API 구현

### Phase 6. 대사

- CSV 업로드 구현
- 파일 파싱 구현
- 내부 거래와 외부 거래 비교 로직 구현
- 대사 결과 조회 API 구현

### Phase 7. 운영성

- 감사 로그 적재
- 관리자 조회 API 구현
- retry 정책 구현
- 장애 시 보상 처리 플로우 구현

### Phase 8. 테스트

- 멱등성 테스트
- 상태 전이 테스트
- 원장 정합성 테스트
- 정산 계산 테스트
- 대사 불일치 탐지 테스트
- timeout 및 retry 시나리오 테스트

## 12. 아직 확정되지 않은 항목

아래 항목은 구현 전에 추가 결정이 필요하다.

- `CAPTURED` 를 별도 API로 둘지 자동 매입으로 둘지
- 부분 환불 허용 여부
- 정산 수수료 정책
- 보류 금액 산정 규칙
- 외부 PG CSV 포맷
- 관리자 인증/인가 방식
- 거래 금액 타입을 `Long` 최소화폐단위로 둘지 `BigDecimal` 로 둘지

## 13. 구현 우선순위

가장 먼저 끝내야 하는 순서는 아래와 같다.

1. 결제 API + `Idempotency-Key`
2. 결제 상태 머신
3. 원장 기록
4. 취소/환불
5. 정산
6. 대사
7. 감사 로그와 관리자 조회
8. retry 및 보상 처리

이 순서를 지키면 가장 핵심인 멱등성, 정합성, 금융 상태 모델링을 먼저 확보할 수 있다.
