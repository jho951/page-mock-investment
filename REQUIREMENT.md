결제·정산·대사 시스템

이게 제일 좋습니다.

단순 제목:

Payment Ledger & Settlement Platform

또는 한국어:

멱등성과 정합성을 고려한 결제·정산 백엔드 시스템
핵심 기능
1. 결제 요청
2. 결제 승인 상태 관리
3. 결제 취소/환불
4. 판매자 정산
5. 내부 원장 기록
6. 외부 PG 거래내역 대사
7. 중복 요청 방지
8. 장애 발생 시 보상 처리
9. 관리자 거래 조회
10. 감사 로그
    왜 좋은가

이 포트폴리오는 핀테크 핵심 역량을 거의 다 보여줍니다.

역량	보여줄 수 있는 기능
트랜잭션	결제 승인, 취소, 정산
정합성	원장, 대사, 보상 처리
보안	민감정보 미저장, 감사 로그
동시성	중복 결제 방지
장애 대응	외부 PG timeout/retry
API 설계	결제/환불/정산 API
운영성	로그, 모니터링, 관리자 조회
4. 추천 아키텍처

사용자 현재 프로젝트 방향을 고려하면 MSA로 가도 됩니다. 다만 처음부터 너무 쪼개면 복잡해지므로, 포트폴리오는 모듈러 모놀리스 → MSA 확장 가능 구조가 좋습니다.

1차 구조
payment-service
settlement-service
ledger-service
reconciliation-service
merchant-service
auth-service
admin-api

처음에는 하나의 Spring Boot 안에서 패키지/모듈로 나누고, README에 “서비스 분리 가능 경계”를 명확히 쓰는 게 좋습니다.

com.example.finpay
payment
ledger
settlement
reconciliation
merchant
auth
audit
5. 포트폴리오 프로젝트 상세 설계
   5.1 결제 요청 API
   POST /api/v1/payments
   Idempotency-Key: pay_20260505_001
   {
   "merchantId": "merchant_001",
   "orderId": "order_001",
   "amount": 30000,
   "currency": "KRW",
   "paymentMethodToken": "tok_abc123"
   }

응답:

{
"paymentId": "pay_001",
"status": "AUTHORIZED",
"amount": 30000,
"approvedAt": "2026-05-05T12:00:00Z"
}

핵심 설명:

같은 Idempotency-Key와 같은 body는 기존 결제 반환
같은 Idempotency-Key와 다른 body는 409 Conflict

지금 이미지 처리 과제에서 했던 idempotency 정책을 결제 도메인에 그대로 확장하면 됩니다.

5.2 결제 상태 모델
READY
AUTHORIZING
AUTHORIZED
CAPTURED
CANCELED
REFUNDED
FAILED

상태 전이표를 README에 넣으세요.

READY -> AUTHORIZING
AUTHORIZING -> AUTHORIZED
AUTHORIZING -> FAILED
AUTHORIZED -> CAPTURED
AUTHORIZED -> CANCELED
CAPTURED -> REFUNDED

이렇게 하면 “금융 상태 모델링”을 보여줄 수 있습니다.

5.3 원장 설계

핵심입니다.

ledger_entries
column	설명
id	원장 ID
transaction_id	거래 ID
account_id	계정 ID
direction	DEBIT / CREDIT
amount	금액
currency	통화
reason	PAYMENT / REFUND / SETTLEMENT
created_at	생성 시각

원칙:

모든 돈의 이동은 ledger entry로 기록한다.
총 debit과 credit은 항상 같아야 한다.
원장은 수정하지 않고 reversal entry로 보정한다.

이 한 문장이 포트폴리오를 강하게 만듭니다.

5.4 정산

판매자 정산은 이렇게 설계합니다.

판매 금액
- 수수료
- 환불 금액
- 보류 금액
  = 정산 금액

API:

POST /api/v1/settlements/daily
GET /api/v1/settlements?merchantId=merchant_001

정산 상태:

CALCULATED
PENDING_PAYOUT
PAID
FAILED
5.5 대사

외부 PG 거래내역 CSV를 업로드한다고 가정합니다.

POST /api/v1/reconciliations/files

대사 결과:

MATCHED
MISSING_INTERNAL
MISSING_EXTERNAL
AMOUNT_MISMATCH
STATUS_MISMATCH

README에 이렇게 쓰면 좋습니다.

내부 payment/ledger 데이터와 외부 PG 정산 파일을 비교하여 누락, 금액 불일치, 상태 불일치를 탐지한다.

핀테크 포트폴리오에서 대사는 매우 강한 차별점입니다.

6. 포트폴리오 3종 구성 추천
   1순위: 결제·정산·대사 시스템
   Payment Ledger & Settlement Platform

필수 포함:

Idempotency-Key
Payment state machine
Ledger
Settlement
Reconciliation
Retry
Audit log
Admin query
2순위: 디지털 인증 플랫폼
Digital Identity & Authentication Platform

기능:

OAuth2/OIDC
MFA
Passkey/WebAuthn
Device binding
Login risk scoring
Audit log
Session management
Token rotation

사용자의 중앙 SSO/MSA 프로젝트와 잘 맞습니다. FIDO/passkey를 넣으면 인증 포트폴리오로 강해집니다.

3순위: 오픈뱅킹/마이데이터 API Aggregator
Financial Data Aggregation API

기능:

은행 API mock 연동
계좌 목록 조회
거래내역 동기화
API rate limit
consent 관리
token refresh
데이터 표준화
장애 격리