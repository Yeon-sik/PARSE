# PARSE 공용화 감사와 Astra 작업 후보

2026-12-13 KST · Yeon-sik/PARSE · 원격 main 기준 · 관제탑 검토용
[후속 실행 결과](parse-task-results.md) · [후보 JSON](PARSE-candidates.json) · [검증 JSON](PARSE-task-results.json)

이 문서는 구현 전 감사 시점의 기록이다. 공개본은 비공개 자료의 경로·식별자를 제외했다.

**첫 작업은 PARSE-01이다.** 배포용 빌드에 개인 설정이 들어가지 않는다는 증거부터 확보한다. 동시에 PARSE-02에서 실제 Gemini 요청과 문서의 불일치를 해소할 기준을 정한다. 두 항목은 배포 전 확인 사항이다. 실제 유출이나 무단 전송이 발생했다는 판단은 포함하지 않는다.

**관제탑에는 Astra 4건과 Codex 11건을 제안한다.** Astra 4건 중 PARSE-03은 기존 BE 조사에 편입한다. 별도 Astra 계약을 하나만 작성한다면 **PARSE-06 승인 문서의 부분 성공·복구 검증**을 권한다. 이미 공용인 core가 Android와 Windows에서 같은 승인·재시도 규칙을 지키는지 시험할 가치가 가장 크다. 나머지 09와 11은 복구 범위와 평가 자료가 준비된 뒤 검토한다.

**지금 공유할 단위는 기존 information-record.v1 계약과 49개 사례의 판정 결과다.** 4개 실제 수신기가 있고 언어가 다르다. 새 SDK·공용 서버·통합 DB를 채택할 근거는 부족하다. PARSE는 증빙·추출·검수·전달을 담당한다. 상품 식별·결제·식사·건강 기록의 최종 쓰기 권한은 기존 소유자에게 남긴다.

## 1. 기준점과 증거 수준

| 대상 | 확인 결과 |
|---|---|
| 감사 시점 로컬 HEAD | d222456eed8e7cacb743d9580d8d6345474ecd6e · 원격 main 대비 고유 0, 뒤처짐 16커밋. 추적 파일 변경 없음 |
| 감사 기준 | [원격 main@81c017f](https://github.com/Yeon-sik/PARSE/commit/81c017f971fd3427d57a13c1c65be656570bb233) · 12월 11일 20시 32분 KST · PR #36 병합. 로컬 HEAD 대비 58개 파일, +2,699 / −118행. 원격 설정은 기존 OCR-App 주소를 유지하고 GitHub 정식 이름과 SHA를 대조했다. |
| 커밋 시각이 가장 늦은 원격 분기 | [열린 PR #37](https://github.com/Yeon-sik/PARSE/pull/37) · 12월 11일 21시 15분 KST · main의 바로 다음 1커밋. JVM CI 중복 실행 축소와 AGENTS.md·CLAUDE.md 추가만 포함. main에 미반영 |
| 주요 차이 | 현재 작업 폴더 이후 #32 진료 장소, #33 처방 공유, #34 PARSE 표시명, #36 브랜드 검수와 문서별 후보 권한·Room 재실행 시험이 들어갔다. 체크아웃을 바꾸지 않고 고정 SHA를 읽었다. |
| 문서 범위 | main에 AGENTS.md·이름이 TODO/ROADMAP인 파일은 없다. 제공된 지침과 [#37의 지침](https://github.com/Yeon-sik/PARSE/blob/fe5fb080159c73c4da6aacd7ca6606ee94e27b4b/AGENTS.md)을 구분했다. Kotlin·Gradle KTS·SQL·Markdown·mjs 표식 검색의 일치 항목은 문서 검증기 정규식이었다. 열린 [#35](https://github.com/Yeon-sik/PARSE/issues/35)와 설계·검증 기록으로 잔여 작업을 판단했다. |
| 근거 한계 | Serena MCP 미제공으로 경로 제한 Git 검색·rg·심볼 호출부 대조를 사용했다. 정적 검색의 부재는 기능 부재를 증명하지 않는다. 로컬 빌드·배포·운영 DB 조회·외부 AI 호출·기기 설치는 수행하지 않았다. 개인 .env와 설치 데이터를 열지 않았다. |

### 관제탑 취합용 참조

아래는 감사 당시의 기준점이다. 기능별 근거는 PARSE main의 고정 SHA를 가리킨다. 다른 프로젝트는 계약과 연동 범위만 비교했다.

| 키 | 브랜치 | SHA | 근거 범위 |
|---|---|---|---|
| PARSE | main | [`81c017f971fd3427d57a13c1c65be656570bb233`](https://github.com/Yeon-sik/PARSE/commit/81c017f971fd3427d57a13c1c65be656570bb233) | 기준 소스와 CI |
| TERON | main | [`3508d412bc4776e82693a3edf2284a61c4948dc9`](https://github.com/Yeon-sik/TERON/commit/3508d412bc4776e82693a3edf2284a61c4948dc9) | [수신 계약 시험](https://github.com/Yeon-sik/TERON/blob/3508d412bc4776e82693a3edf2284a61c4948dc9/app/src/test/kotlin/com/yeonsik/fitnessapp/feature/information/InformationRecordContractTest.kt) |
| PRIC | main | [`6c74baf9b1f64ba7ba64ce07af88e03e3b40b19c`](https://github.com/Yeon-sik/PRIC/commit/6c74baf9b1f64ba7ba64ce07af88e03e3b40b19c) | [수신 계약 시험](https://github.com/Yeon-sik/PRIC/blob/6c74baf9b1f64ba7ba64ce07af88e03e3b40b19c/src/domain/information-record.test.ts) |
| PARSE-pr37 | chore/ci-cost-soma-links | [`fe5fb080159c73c4da6aacd7ca6606ee94e27b4b`](https://github.com/Yeon-sik/PARSE/commit/fe5fb080159c73c4da6aacd7ca6606ee94e27b4b) | open PR 37 |

소유권·계약·로드맵과의 관련성은 중복 제거를 위한 참고 자료다. P0는 PARSE 내부 우선순위이며 통합 관제 순위를 변경하지 않는다.

## 2. 구조와 구현 범위

[설정](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/settings.gradle.kts) · [버전](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/gradle/libs.versions.toml) · [Android 구성](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/build.gradle.kts#L214-L243) · [Desktop 구성](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/build.gradle.kts). Kotlin 2.4.10, AGP 9.3.1, Java 17, coroutines, kotlinx.serialization, Compose, Room 2.8.4, ML Kit 문서 스캐너와 한국어 OCR을 사용한다. Android 0.2.2(20), min 24, target/compile 37, applicationId `com.pricetrace.receiptocr`을 유지한다.

| 모듈 | 실제 책임과 경계 | main Kotlin 파일 수 |
|---|---|---:|
| app | Android Compose, 검수·기기 설정·파일 공유·직접 Gemini 클라이언트. core와 receipt-scanner 사용 | 50 |
| receipt-scanner | Android 촬영·OCR·레이아웃·영수증/영양 파서·교정 정책·Room·파일. core 사용 | 33 |
| core | JVM 도메인·직렬화·검증·검수·증빙·목적지 의존 순서·gateway·발행 초안. 두 UI가 이미 공유 | 89 |
| desktop-app | Compose Desktop, 파일 입력·일괄 검수·세션·복구·전송. core 사용. Android 스캐너 의존 없음 | 30 |

### 데이터가 이동하는 세 경로

1. **촬영과 검수** — 페이지 이미지·OCR 줄과 좌표 → 영수증 또는 영양 초안 → 합계·근거 검증 및 선택적 AI 후보 → 사용자 검수 → receipt.v2 내보내기 또는 해당 전용 계약. 원본·수정·검증을 구분한다. 수정 이력 평가와 영양 블로그 초안·이미지·공유 기능도 있다. [영수증 파서](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/parser/ReceiptParser.kt) · [발행 범위](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/BLOG_PUBLISHING_V1.md)
2. **구조화 문서와 목적지별 제출** — [버전별 codec](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/YeonsikOcrEnvelopeCodec.kt#L16-L41)이 v1~v5를 분기한다. [번들](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/YEONSIK_BUNDLE_V1.md)은 manifest·canonical·증빙의 해시와 크기를 검사한다. 상점·식당·포장상품·구매·외식 구매를 구분하고 9개 전용 projection을 계획한다. 예를 들어 PRIC 품목 식별이 있어야 후속 결제·영양 전송을 진행하는 경로가 있다. 모든 문서가 모든 목적지로 가지 않는다. [V5 의존 순서와 과거 검증](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/validation/OCR_V5_PIPELINE_COMPLETION.md)
3. **범용 정보 전달** — 원본 보관 → 소유 앱과 구조화 값 검수 → 프로젝트·계정 재확인 → 해당 수신함 RPC → 저장 본문 재조회. **전달 완료는 검토함 도착**이다. 실제 도메인 기록 반영은 수신 앱의 별도 승인이다. 처방 사진·JSON은 Android 명시적 파일 공유 경로도 있다. [전달 설계](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/INFORMATION_DELIVERY_PROJECTION.md) · [처방](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/HEALTH_PRESCRIPTION_HANDOFF.md)

| 데이터 | 구현과 보존 경계 |
|---|---|
| 촬영 세션 | Room v14의 scan_sessions, receipt_pages, review_edits, price_observation_queue. 별도 파일에 원본·초안 보관. migration 1→14 정의가 있고 exportSchema=false다. |
| 표준 문서 | ingestion_sessions, ingestion_projections, ingestion_attachments. canonical/import/bundle 지문, 문서별 후보 키, projection별 revision·idempotency key·시도·remote ID. PENDING, BLOCKED, UPLOADED, FAILED, DISABLED를 구분한다. |
| 증빙 | Supabase 대상 canonical_artifacts, evidence_objects, evidence_bindings, verification_events, canonical_revisions, canonical_edit_events 및 소유자 정책 SQL. 실제 운영 적용 순서와 현재 정책은 미확인이다. |
| 정보 보관함 | 양 플랫폼에 별도 파일 저장소가 있다. v1은 1 MiB·깊이 64 제한과 중복 JSON 키 거부를 규정한다. 전달 journal의 SENDING, DELIVERED, RETRY_REQUIRED는 전용 projection 상태와 다르다. |
| 소유자 | fitness→TERON 운동·섭취·현 영양, cashos→LUCA 금융, pricetrace→PRIC 상품·장소·가격, healthtrace→TALA 건강. 새 Nutrition 분리나 LATO 대상 변경은 미승인이다. 기존 wire 값은 유지한다. |

### 완료·미완료·보류 판정

- **구현 확인** — 위 세 경로, 브랜드 V2·저장된 식별 연결·영양과 구매의 전용 제출·진료 장소·처방 전달이 소스에 있다. [PR #36](https://github.com/Yeon-sik/PARSE/pull/36)은 PRIC 로그인과 현 버전 실기기 검증을 후속으로 기록했다. [11월 7일 A25 기록](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/validation/2026-11-07-physical-device-information-flow.md)은 당시 5개 앱의 보존 설치와 같은 UUID 재전송 근거다. 12월 main의 검증으로 확대하지 않는다.
- **계획·추가 근거 필요** — [범용 정보 계획](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/UNIVERSAL_INFORMATION_PLAN.md)의 임의 PDF·음성·영상·센서 자동 추출, [Capacitor 연동 설계](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/PRICETRACE_CAPACITOR_INTEGRATION.md), 범용 원문의 모든 도메인 자동 변환은 완료로 잡지 않았다. 11월 6일 계획 일부는 후속 검토함·반영 기록이 보완한다. 전체 앱 복원·양방향 세션 동기화·벡터 검색·중앙 장애 추적은 확인 범위 안에서 입증되지 않았다.
- **문서 부채** — [README](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/README.md)는 8월 기준과 schema v4 설명, [상세 문서](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/Project_Detail.md)는 10월 30일, [제약 목록](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/KNOWN_LIMITATIONS.md)은 0.2.0을 인용한다. [DEC017](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/Decisions.md)은 개인용 전체 환경 주입 결정을 명시한다. 최신 코드와 다른 전송 설명은 02에서 우선 다룬다.
- **유지보수 부채** — ReceiptAppViewModel 5,677행, ReceiptScreens 5,812행, IngestionOrchestrator 2,550행, PriceTraceCanonicalGateway 1,673행이다. 특히 승인·재시도·계정 전환이 연결되는 부분은 06에서 행동을 먼저 고정한다. 행 수만으로 분리 결정을 내리지 않는다.

## 3. 직접 대조한 결과

### 계약과 실제 소비자

- PARSE와 수신기 네 곳의 원격 SHA에서 `contracts/information-record.v1.md`, `.cases.json`, `.raw-cases.json` 총 15개를 대조했다. 문서와 raw는 각각 Git blob이 같다. cases는 LUCA·TALA와 다른 세 곳의 blob이 다르지만 기존 검사기의 BOM·줄바꿈·끝 공백 규칙을 적용하면 같다. **의미 있는 미러 차이 0건**이다. 전체 blob SHA는 JSON에 있다.
- 구조화 29개(허용 4·거부 25), 원문 20개(허용 4·거부 16)다. 네 수신기 모두 두 파일을 참조하는 테스트가 있다. 이번에는 GitHub 파일을 직접 비교했다. 5개 구현의 245개 개별 판정 실행 결과는 수집하지 않았다. `fitness-external-reference.v1`은 별도 전용 계약으로 유지한다.
- **공용화 분류** — 영수증 산술·식당 지점·브랜드 승인·검수 UI는 제품 고유다. 계약 사례·권한·실패 증상·복원 점검은 재사용 가능하다. HTTP 전송기와 양 플랫폼 색상은 실제 중복 사례다. 독립 도구 검토 순서는 05의 판정 집계기, 11의 평가기다. 현재 검증된 공통 인터페이스는 v1 파일과 사례다. 범용 실행 엔진의 두 번째 독립 소비자는 확인되지 않았다.

### 이슈 #35의 네 분기

숫자는 `git rev-list --left-right --count main...분기`의 main 전용 / 분기 전용 커밋 수다. 테스트 비교는 공통 조상 이후 추가된 *Test.kt의 함수 선언 이름이 현재 같은 경로에 남아 있는지 확인했다.

| 분기 | 전용 수 | 확인 결과와 판정 |
|---|---:|---|
| [ocr-v5-purchase-authority-recovery](https://github.com/Yeon-sik/PARSE/commit/a81b354aac8227da5438dbd88b5703f5b7568a8d) | 47 / 8 | 공통 조상 97fb78b와 전체 tree가 5f1cde79cae7212e3ebbf28180b68f59632c7166으로 동일하다. 당시 순변경 0개다. 재병합 근거 없음 |
| [ocr-v5-restaurant-purchase](https://github.com/Yeon-sik/PARSE/commit/1cc88bb9d885b05ade3fa09c1777568541db3417) | 50 / 2 | d8e64f8 이후 33개 파일. 추가 함수명 20/20 확인. 아래 분기와 이력이 겹친다. |
| [preserve-restaurant-branch](https://github.com/Yeon-sik/PARSE/commit/9cebed85c6c0d1381d965c5dcfcad413c30497c6) | 50 / 5 | d8e64f8 이후 56개 파일. 추가 함수명 45/45 확인. 앞의 20개와 합산하지 않는다. 지점·옵션·영양 계약 동작은 04에서 검증한다. |
| [pricetrace-brand-resolution](https://github.com/Yeon-sik/PARSE/commit/250cc7522d39eb551e6957c4d8ad96c18f5c30b8) | 34 / 0 | main의 조상이다. #36까지의 변경을 기준으로 실기기·수신기 호환성을 판단한다. |

함수명 보존은 테스트 본문·실행·의미 동등성의 증거가 아니다. 브랜치 정리나 이슈 종료를 제안할 근거로 사용하지 않는다.

### CI와 검증 한계

| SHA | GitHub Actions 기록 |
|---|---|
| main push `81c017f` | [Validate and publish project docs · success](https://github.com/Yeon-sik/PARSE/actions/runs/48773978351) · [JVM CI · success](https://github.com/Yeon-sik/PARSE/actions/runs/48773978357) |
| #36 PR `de7e51c` | [Validate and publish project docs · success](https://github.com/Yeon-sik/PARSE/actions/runs/48773067017) · [JVM CI · success](https://github.com/Yeon-sik/PARSE/actions/runs/48773066998) · [Receipt store migration · success](https://github.com/Yeon-sik/PARSE/actions/runs/48773067016) |
| #37 PR `fe5fb08` | [JVM CI · success](https://github.com/Yeon-sik/PARSE/actions/runs/48780733939) |

테스트 소스 디렉터리의 Kotlin 파일은 JVM 110개와 Android 계측 20개다. 파일 수와 통과한 테스트 수는 다르다. Room은 API 35 에뮬레이터에서 지정한 migration·brand sidecar·multi-candidate 세 클래스 대상이다. main push에 동일 검사가 있었다고 간주하지 않았다. 로컬 .env에 쓰는 CI 준비 도구와 hosted 검증·배포 스크립트는 실행하지 않았다.

## 4. 관제탑 우선순위와 공용화 비교

P0는 배포·기존 데이터의 선결 확인, P1은 다음 통합의 신뢰성, P2는 반복 비용과 품질 개선, P3는 수요 확인 후 판단이다. 난이도는 단일 파일·화면(하), 한 제품의 여러 경로(중), 복수 저장소·데이터 보존·검증 설계(상), 여러 실패 시점과 승인 경계의 결합(최상)으로 평가했다.

**◎ 우선 · ○ 병행 · △ 조건 충족 후 재검토 · — 현 단계 제외**. 독립 API는 새로운 서비스화를 뜻한다. 이미 소유자가 제공하는 RPC는 그대로 둔다.

| ID | 작업 | 순위 | 담당 | 난도 | 문서 | 계약 | 템플릿 | 패키지·도구 | API | 유지 |
|---|---|---|---|---|---:|---:|---:|---:|---:|---:|
| [01](#parse-01) | release에 개인 설정이 들어가는 경로 분리 | P0 | Codex | 중 | ○ | — | ◎ | — | — | ○ |
| [02](#parse-02) | Gemini 전송 고지와 요청 본문 일치 검증 | P0 | Codex | 중 | ◎ | ○ | — | △ | △ | ○ |
| [03](#parse-03) | 증빙·수정 이력의 소유자 및 마이그레이션 대조 | P0 | Astra | 상 | ○ | ◎ | — | — | △ | ○ |
| [04](#parse-04) | 이슈 #35의 잔여 호환성 판정 | P0 | Codex | 중 | ○ | ○ | — | — | — | ◎ |
| [05](#parse-05) | 5개 저장소의 v1 계약 적합성 결과 통합 | P1 | Codex | 중 | ○ | ◎ | ○ | △ | — | — |
| [06](#parse-06) | 승인된 문서의 부분 성공·복구 규칙 검증 | P1 | Astra | 최상 | ○ | ◎ | — | △ | — | ○ |
| [07](#parse-07) | 수신 계정과 재인증 경계 테스트 | P1 | Codex | 중 | ◎ | ○ | — | △ | — | — |
| [08](#parse-08) | 검사 누락과 로컬 초기화 덮어쓰기 방지 | P1 | Codex | 중 | ○ | — | ◎ | — | — | ○ |
| [09](#parse-09) | 원문·수정 이력·전송 상태 복원 설계 | P1 | Astra | 상 | ○ | ○ | — | △ | — | ◎ |
| [10](#parse-10) | 처방 공유 임시본의 수명 검증 | P1 | Codex | 중 | ◎ | — | — | △ | — | ○ |
| [11](#parse-11) | OCR·AI 후보의 근거와 검수 비용 평가 | P2 | Astra | 상 | ○ | ○ | — | △ | — | ◎ |
| [12](#parse-12) | API 실패 분류와 재시도 안내 대조 | P2 | Codex | 중 | ◎ | ○ | — | △ | — | ○ |
| [13](#parse-13) | 개인정보를 뺀 장애 진단 형식 | P2 | Codex | 중 | ○ | ◎ | ○ | — | — | ○ |
| [14](#parse-14) | 플랫폼별 의미 색상 차이 관리 | P3 | Codex | 하 | ◎ | ○ | — | △ | — | ○ |
| [15](#parse-15) | 보관함 검색 수요와 기준선 확인 | P3 | Codex | 하 | △ | — | — | — | — | ◎ |

**인계 순서** — Codex는 01·02의 배포 경계와 04의 현황표를 준비한다. Astra는 03의 SQL 출처를 BE 대장에 합친다. 05·07·08의 결과로 06의 입력을 고정하고 09의 복원 시점을 결정한다. 10은 독립적으로 검증 가능하다. 11은 승인된 정답 표본이 필요하다. 12·13은 공통 진단 규칙으로 묶을 수 있다. 14·15는 선행 출시 조건에서 제외한다.

## 5. 후보별 작업 카드

각 카드의 관련 파일은 고정 SHA의 원본으로 연결한다. 비교표의 여섯 방식을 JSON에도 개별 기록했다. 아래 완료 조건은 향후 작업의 검수 기준이다.

<a id="parse-01"></a>
### PARSE-01 · release에 개인 설정이 들어가는 경로 분리

**P0 · Codex · 난이도 중**　중복 예상
중복 제거 키 `release.secret-boundary` · LATO 참고 · PARSE 독립

| 항목 | 판정 |
|---|---|
| 현재 구현 | 개인용 자동 주입 구현. defaultConfig에서 Gemini 키·영양 계정과 dotEnv 전체를 BuildConfig로 만들고 기본 키·비밀번호를 실제로 참조한다. 릴리스 축소 설정은 있다. |
| 문제 | 어떤 개인 설정이 최종 산출물에 남는지 보증이 없다. 실제 APK 노출 여부는 미확인. |
| 재사용 대상 | PARSE Android 우선. 개인판과 상용판을 구분하는 통합 관제 제품은 정책만 재사용 가능. |
| 권장 방식 | **템플릿** — 공개 설정 허용 목록과 합성 비밀값 검사 절차를 템플릿으로 공유한다. 앱별 저장 키와 로그인은 유지한다. |
| 선행 조건 | 개인판과 배포판 대상 정의, 공개 가능 설정 구분. 기존 Keystore와 설치 식별자 보존. |
| 기대 효과 | 외부 배포 때 개인 계정 혼입을 자동 차단한다. |
| 데이터·보안·회귀 위험 | 계정 노출, 개인판 자동 로그인 중단, 키 손실. |
| 완료 조건과 검증 | 가짜 키·비밀번호·임의 환경 변수로 비공개 시험 빌드. 배포용 생성 소스·APK·로그에서 표식 0건, 공개 설정만으로 기동, 기존 개인판 세션 유지 확인. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[build.gradle.kts L223-243](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/build.gradle.kts#L223-L243) · [ReceiptScreens.kt L2200](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/ReceiptScreens.kt#L2200) · [EncryptedGeminiApiKeyStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/gemini/EncryptedGeminiApiKeyStore.kt) · [EncryptedStringStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/security/EncryptedStringStore.kt) · [Decisions.md](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/Decisions.md)

<a id="parse-02"></a>
### PARSE-02 · Gemini 전송 고지와 요청 본문 일치 검증

**P0 · Codex · 난이도 중**　고유+중복 예상
중복 제거 키 `ai.egress.receipt` · CTX와 경계만 공유

| 항목 | 판정 |
|---|---|
| 현재 구현 | 개인정보 문서는 판매처 제외로 적었으나 화면과 요청은 판매처 5필드 및 상품 최대 7행을 포함한다. OCR 근거와 선택 crop을 직접 전송하는 경로가 있다. store=false 설정도 확인했다. |
| 문제 | 서로 다른 전송 명세가 검토·배포 판단을 왜곡한다. 화면에는 전송 고지가 있다. |
| 재사용 대상 | 영수증·영양 라벨 두 경로. 외부 컨텍스트 소비자는 미확인. |
| 권장 방식 | **문서·패턴** — 현재 요청 필드·이미지·제외 항목을 한 표로 대조한다. 기존 허용 범위 확정 후 문서와 직렬화 테스트를 연결한다. 공용 모델 서버는 별도 결정이다. |
| 선행 조건 | 문서와 화면 중 어떤 정책을 유지할지 소유자 결정. 결정 전 전송 확대 금지. |
| 기대 효과 | 민감 필드의 의도하지 않은 추가와 설명 불일치를 검출한다. |
| 데이터·보안·회귀 위험 | 주소·연락처와 주변 crop 노출, 근거 손실, 모델의 잘못된 자동 확정. |
| 완료 조건과 검증 | 가짜 판매처·카드·회원번호가 섞인 합성 OCR로 모의 전송을 캡처한다. 승인 필드만 허용하고 텍스트·이미지·로그 금지 표식 0건, 미요청 시 호출 0건, 후보 적용 전 확정 0건을 검증한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[PRIVACY_BOUNDARIES.md L26-29](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/PRIVACY_BOUNDARIES.md#L26-L29) · [GEMINI_CORRECTION_SETUP.md L73-84](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/GEMINI_CORRECTION_SETUP.md#L73-L84) · [ReceiptScreens.kt L3888-3890](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/ReceiptScreens.kt#L3888-L3890) · [ReceiptCorrectionModels.kt L155-224](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/correction/ReceiptCorrectionModels.kt#L155-L224) · [ReceiptMerchantFieldSemantics.kt L14-20](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/correction/ReceiptMerchantFieldSemantics.kt#L14-L20) · [ReceiptCorrectionPrompt.kt L26-42](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/correction/ReceiptCorrectionPrompt.kt#L26-L42) · [ReceiptAppViewModel.kt L3932-3970](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/ReceiptAppViewModel.kt#L3932-L3970) · [GeminiInteractionsProtocol.kt L37-76](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/gemini/GeminiInteractionsProtocol.kt#L37-L76) · [DirectGeminiReceiptCorrectionSuggester.kt L53-60](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/gemini/DirectGeminiReceiptCorrectionSuggester.kt#L53-L60) · [ReceiptCorrectionPolicyTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/test/java/com/pricetrace/receiptscanner/correction/ReceiptCorrectionPolicyTest.kt)

<a id="parse-03"></a>
### PARSE-03 · 증빙·수정 이력의 소유자 및 마이그레이션 대조

**P0 · Astra · 난이도 상**　고유+계약
중복 제거 키 `backend.evidence.owner` · BE 하위 증거 · 별도 PoC 금지

| 항목 | 판정 |
|---|---|
| 현재 구현 | 증빙·바인딩·검증 이벤트와 revision·edit event, 소유자 정책 및 후속 보정 SQL이 있다. TERON private link용 SQL도 별도 디렉터리에 있다. |
| 문제 | 같은 날짜 접두어의 초기·후속 파일 및 다른 제품 대상 SQL을 경로만 보고 재적용하면 안 된다. 운영 반영 순서는 미확인이다. |
| 재사용 대상 | PARSE 증빙과 BE 담당. TERON은 링크 계약 상대이며 증빙 저장소 소비자로 가정하지 않는다. |
| 권장 방식 | **계약·Schema** — BE 대장에 경로·내용 해시·논리 DB·소유자·부모 참조·정책을 붙인다. 기존 SQL은 제품에 유지한다. |
| 선행 조건 | BE 환경 목록과 승인된 이력 자료. 격리 시험은 별도 승인 후 수행. |
| 기대 효과 | 공동 백엔드 결정 전에 SQL 재실행과 타인 원본 연결 위험을 식별한다. |
| 데이터·보안·회귀 위험 | 계정 간 증빙 연결, 민감 원본 노출, 불변 이력 파손. |
| 완료 조건과 검증 | 4개 증빙 SQL과 연동 SQL을 환경별로 적용·불일치·미확인으로 구분한다. 승인된 격리 DB에서 A 본인 성공, B·익명·다른 부모·수정된 지문 거부를 smoke와 대조한다. 운영 실행 0건. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제 / TERON
[20260912_evidence_store.sql](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/infra/evidence-supabase/migrations/20260912_evidence_store.sql) · [20260912_evidence_store_followup.sql](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/infra/evidence-supabase/migrations/20260912_evidence_store_followup.sql) · [20260916_canonical_revision_store.sql](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/infra/evidence-supabase/migrations/20260916_canonical_revision_store.sql) · [20261003_fix_canonical_revision_owner_rls.sql](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/infra/evidence-supabase/migrations/20261003_fix_canonical_revision_owner_rls.sql) · [canonical_revision_rls_smoke.sql](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/infra/evidence-supabase/tests/canonical_revision_rls_smoke.sql) · [EvidenceArchive.kt L95-161](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/EvidenceArchive.kt#L95-L161) · [20261013100505_private_ocr_purchase_nutrition_link.sql](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/integrations/fitness/supabase/migrations/20261013100505_private_ocr_purchase_nutrition_link.sql)

<a id="parse-04"></a>
### PARSE-04 · 이슈 #35의 잔여 호환성 판정

**P0 · Codex · 난이도 중**　고유
중복 제거 키 `parse.fork-reconciliation` · PARSE #35 · #34/#36 재구현 금지

| 항목 | 판정 |
|---|---|
| 현재 구현 | 브랜드 V2와 문서별 후보 권한은 main에 통합됐다. 구 브랜치 4개의 이력·트리·테스트 선언 대조는 본문 참조. |
| 문제 | 이력 차이를 미구현으로 오인하면 기존 구매·식당 기능과 권한 수정이 되돌아갈 수 있다. |
| 재사용 대상 | PARSE Android·Windows, PRIC·LUCA·TERON 경계. |
| 권장 방식 | **제품 유지** — 과거 커밋별로 현재 코드·테스트·누락 여부만 대응시킨다. 의미상 누락이 입증된 경우에만 별도 수정 후보를 만든다. |
| 선행 조건 | #35 잔여 체크리스트, PRIC V2와 구매 기준 자료. 설치 검증은 별도 시험 기기·보존 계획 필요. |
| 기대 효과 | 중복 병합을 막고 기존 증빙과 후보 키를 보호한다. |
| 데이터·보안·회귀 위험 | 문서 간 승인 혼선, 지점 오연결, 앱 ID·서명·설치 자료 손실. |
| 완료 조건과 검증 | 4개 분기별 차이 판정표, 지점·옵션·영양·후보 A/B의 승인/수정/재시작 회귀 통과. 구 버전에서 시험 업그레이드 전후 DB 행·파일 해시·서명 대조, UI와 저장소 링크 점검. 실제 로그인 증거는 별도 표시. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 PRIC / TERON / LUCA
[PriceTraceBrandClient.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptocr/pricetrace/PriceTraceBrandClient.kt) · [ProductBrandResolution.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/ProductBrandResolution.kt) · [CandidateAuthorityPreservationTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptocr/pricetrace/CandidateAuthorityPreservationTest.kt) · [MultiCandidateAuthorityRoomTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/androidTest/java/com/pricetrace/receiptscanner/storage/MultiCandidateAuthorityRoomTest.kt) · [MultiCandidateAuthorityPersistenceTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/test/kotlin/com/yeonsik/ingestion/desktop/MultiCandidateAuthorityPersistenceTest.kt) · [RestaurantBranchSourceTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/ingestion/RestaurantBranchSourceTest.kt) · [YeonsikOcrV5Test.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/ingestion/YeonsikOcrV5Test.kt)

<a id="parse-05"></a>
### PARSE-05 · 5개 저장소의 v1 계약 적합성 결과 통합

**P1 · Codex · 난이도 중**　계약+도구 후보
중복 제거 키 `information-record.v1.conformance` · 통합 계약 목록 · GH는 결과만 참조

| 항목 | 판정 |
|---|---|
| 현재 구현 | 기준 문서·두 벡터 파일·미러 검사기가 있고 4개 수신 테스트가 모두 이를 참조한다. 최신 내용 비교 통과. 각 파서 실행 결과는 별도다. |
| 문제 | 내용 일치만 확인하면 Kotlin·TypeScript·Dart의 숫자 정밀도와 중복 키 처리 차이를 놓친다. |
| 재사용 대상 | PARSE, TERON, LUCA, PRIC, TALA 모두 확인. |
| 권장 방식 | **계약·Schema** — 기존 계약·벡터를 그대로 공유하고 제품별 판정 결과만 모은다. 여러 CI에서 같은 실행기가 필요해질 때 얇은 독립 검사 도구를 검토한다. |
| 선행 조건 | 5개 SHA를 고정하고 각 CI가 비공개 소스를 옮기지 않고 사례별 결과를 낼 수 있어야 한다. |
| 기대 효과 | 계약 변경 시 어느 수신기가 깨지는지 식별한다. |
| 데이터·보안·회귀 위험 | 오래된 미러, 숫자 손실, 저장소 간 과도한 읽기 권한. |
| 완료 조건과 검증 | 각 구현의 29개 구조화 및 20개 원문 사례 결과와 미실행을 분리해 기록한다. 예상 불일치 0건, 의도적 한 건 변경은 실패, CRLF·파일 끝 개행 차이는 통과한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 TERON / LUCA / TALA / PRIC / 통합 관제
[information-record.v1.md](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/contracts/information-record.v1.md) · [information-record.v1.cases.json](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/contracts/information-record.v1.cases.json) · [information-record.v1.raw-cases.json](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/contracts/information-record.v1.raw-cases.json) · [verify-information-contract-mirrors.mjs](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/scripts/verify-information-contract-mirrors.mjs) · [InformationRecord.kt L26-46](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationRecord.kt#L26-L46) · [InformationRecordTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/information/InformationRecordTest.kt)

<a id="parse-06"></a>
### PARSE-06 · 승인된 문서의 부분 성공·복구 규칙 검증

**P1 · Astra · 난이도 최상**　고유+계약
중복 제거 키 `parse.projection-recovery` · SYNC에 장애 사례 제공 · PARSE 전용

| 항목 | 판정 |
|---|---|
| 현재 구현 | 기존 planner·orchestrator에 의존 순서와 선택 재시도, 지문·원격 ID·승인 상태 저장이 있다. 일반 검토함 전송은 별도 journal과 재조회 경로다. |
| 문제 | 원격 성공 직후 종료, 일부 후보 수정, 계정 변경이 겹칠 때 재전송 범위를 추적하기 어렵다. |
| 재사용 대상 | Android·Windows가 core를 공유한다. PRIC·LUCA·TERON은 전용 경로의 상대, TALA는 별도 검토함 경로다. |
| 권장 방식 | **계약·Schema** — 우선 원래 core 안에서 상태 전이표와 플랫폼 공통 장애 시나리오를 만든다. 독립 엔진은 동일한 승인·복구 의미가 필요한 두 번째 제품이 확인될 때 검토한다. |
| 선행 조건 | 04의 권한 기준, 07의 계정 경계, 가짜 저장소와 가짜 수신기. 실서버 불필요. |
| 기대 효과 | 재시도 회귀와 중복 결제 기록·식사 생성을 줄인다. |
| 데이터·보안·회귀 위험 | 승인 우회, 중복 반영, 다른 사용자 전송, 이미 성공한 단계 무효화. |
| 완료 조건과 검증 | 동일 문서 재시도, 응답 유실, 로컬 저장 직전 종료, A 유지/B 수정, 계정 전환, 종속 단계 실패를 양쪽 저장소에서 재생한다. 승인 없는 쓰기 0건, 논리 효과 1회, 성공한 무관 단계 유지, 불확실하면 재확인 상태를 검증한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 PRIC / TERON / LUCA / TALA / 통합 관제
[CanonicalProjectionPlanner.kt L12-28](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/CanonicalProjectionPlanner.kt#L12-L28) · [IngestionOrchestrator.kt L901-932](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/IngestionOrchestrator.kt#L901-L932) · [IngestionOrchestrator.kt L1584-1625](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/IngestionOrchestrator.kt#L1584-L1625) · [IngestionModels.kt L1268-1299](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/IngestionModels.kt#L1268-L1299) · [InformationDeliveryGateway.kt L71-95](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationDeliveryGateway.kt#L71-L95) · [DesktopProjectionCompletionPersistenceTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/test/kotlin/com/yeonsik/ingestion/desktop/DesktopProjectionCompletionPersistenceTest.kt) · [CanonicalDeliveryRoutingTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/ingestion/CanonicalDeliveryRoutingTest.kt) · [OwnerConfirmedPurchaseRecoveryTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/ingestion/OwnerConfirmedPurchaseRecoveryTest.kt)

<a id="parse-07"></a>
### PARSE-07 · 수신 계정과 재인증 경계 테스트

**P1 · Codex · 난이도 중**　중복 예상
중복 제거 키 `identity.destination-binding` · ID 하위 조사 · 계정 통합 제외

| 항목 | 판정 |
|---|---|
| 현재 구현 | owner별 연결, origin·userId·fingerprint 재검사, 401 갱신과 사용자 검증이 있다. Android 암호화 저장과 데스크톱 런타임 설정 경로가 다르다. |
| 문제 | 제품별 세션을 동일인으로 간주하거나 갱신 중 다른 계정으로 저장할 위험이 있다. |
| 재사용 대상 | 4개 소유자별 연결과 Evidence 인증. ID 담당이 테스트 자료를 재사용 가능하다. |
| 권장 방식 | **문서·패턴** — 연결·로그아웃·토큰 갱신 실패 표를 ID에 제공한다. 인증 SDK와 단일 계정 매핑은 ID 결정에 맡긴다. |
| 선행 조건 | 프로젝트·사용자·로컬 프로필 식별자의 의미 구분. 합성 계정 A/B. |
| 기대 효과 | 계정 전환 중 잘못된 수신함으로 가는 경로를 차단한다. |
| 데이터·보안·회귀 위험 | 토큰 재사용, 자격증명 로그, 로그아웃 후 미전송 기록 소실. |
| 완료 조건과 검증 | 요청 준비 후 계정 변경, 토큰 갱신 중 로그아웃, 서버 교체, 다른 사용자 토큰 응답을 주입한다. 다른 계정에 쓰기 0건, 재확인 유도, 원본 유지, 로그 내 토큰 0건. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제 / PRIC / TERON / LUCA / TALA
[InformationConnectionAdapters.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationConnectionAdapters.kt) · [InformationDeliveryGateway.kt L98-136](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationDeliveryGateway.kt#L98-L136) · [AndroidInformationConnections.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/information/AndroidInformationConnections.kt) · [DesktopCredentialStores.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/DesktopCredentialStores.kt) · [DesktopRuntimeConfig.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/DesktopRuntimeConfig.kt) · [EncryptedStringStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/security/EncryptedStringStore.kt) · [InformationDeliveryTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/information/InformationDeliveryTest.kt)

<a id="parse-08"></a>
### PARSE-08 · 검사 누락과 로컬 초기화 덮어쓰기 방지

**P1 · Codex · 난이도 중**　중복 예상
중복 제거 키 `ci.android-scanner` · PR #37과 범위 분리

| 항목 | 판정 |
|---|---|
| 현재 구현 | JVM CI는 core·app·desktop을 실행한다. Room PR 검사는 세 클래스만 지정한다. prepare-ci-env.py는 루트 .env에 쓴다. |
| 문제 | scanner JVM 테스트의 독립 실행이 빠졌다. 로컬에서 CI 준비 스크립트를 그대로 쓰면 개인 설정을 덮어쓸 수 있다. |
| 재사용 대상 | PARSE 우선. Kotlin·Android 앱에서 격리 초기화 패턴 재사용 가능. |
| 권장 방식 | **템플릿** — 기존 workflow에 맞춘 모듈 검사표와 임시 작업공간 예시를 공유한다. PR #37의 실행 조건·중복 취소는 재작성하지 않는다. |
| 선행 조건 | 기존 PR 결과 확인, 비밀값 없는 샘플, CI 비용 및 필수 검사 정책. |
| 기대 효과 | 파서·개인정보 회귀를 검출하고 초기화 시 개발자 설정을 보존한다. |
| 데이터·보안·회귀 위험 | 개인 설정 소실, 조건부 검사 누락, 에뮬레이터 비용 증가. |
| 완료 조건과 검증 | 폐기 가능한 복사본에서 기존 .env 표식 보존과 빈 환경 초기화를 모두 확인한다. :receipt-scanner:testDebugUnitTest 실패가 CI 실패로 이어지고 기존 3개 JVM 및 Room 검사가 유지되는지 확인한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 PARSE-pr37
[ci.yml](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/.github/workflows/ci.yml) · [receipt-store.yml](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/.github/workflows/receipt-store.yml) · [prepare-ci-env.py](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/.github/prepare-ci-env.py) · [build.gradle.kts](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/build.gradle.kts) · [GenericReceiptParserTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/test/java/com/pricetrace/receiptscanner/parser/GenericReceiptParserTest.kt) · [ReceiptCorrectionPolicyTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/test/java/com/pricetrace/receiptscanner/correction/ReceiptCorrectionPolicyTest.kt)

<a id="parse-09"></a>
### PARSE-09 · 원문·수정 이력·전송 상태 복원 설계

**P1 · Astra · 난이도 상**　고유+계약
중복 제거 키 `parse.recovery.manifest` · SYNC 장애 규칙 참조 · 제품 간 동기화 제외

| 항목 | 판정 |
|---|---|
| 현재 구현 | Room v14와 앱 파일, desktop 세션, 보관함, .yeonsik 해시 검사가 각각 존재한다. 앱의 전체 상태를 일관되게 백업하고 복구하는 경로는 확인되지 않았다. |
| 문제 | 단일 문서 내보내기만으로 원본·승인·전송 영수증 전체의 시점 일치를 보장할 수 없다. |
| 재사용 대상 | PARSE 양 플랫폼 우선. 타 제품은 복원 점검표만 후보. |
| 권장 방식 | **제품 유지** — 제품 안에서 읽기 전용 복구 목록과 모의 복원 절차를 먼저 설계한다. 실제 백업 형식이나 클라우드 서비스 채택은 보류한다. |
| 선행 조건 | 보관 범위·암호화 키 복구·계정 재확인 결정, 06의 불확실한 쓰기 정의. |
| 기대 효과 | 기기 교체와 장애에서 원본 누락·이중 제출을 발견한다. |
| 데이터·보안·회귀 위험 | 건강 사진 유출, 토큰 동봉, 다른 계정에서 재전송, 정상 상태 덮어쓰기. |
| 완료 조건과 검증 | 합성 Room 구버전·v14와 desktop 세션을 별도 빈 위치에 복원한다. 해시·행 수·수정 순서·승인 지문 대조, 손상·중복·잘린 파일 거부, 자격증명·자동 전송 0건, 원본 불변을 증명한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[ReceiptDatabase.kt L10-22](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/storage/ReceiptDatabase.kt#L10-L22) · [ReceiptEntities.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/storage/ReceiptEntities.kt) · [IngestionEntities.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/storage/IngestionEntities.kt) · [ReceiptFileStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/storage/ReceiptFileStore.kt) · [DesktopSessionStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/DesktopSessionStore.kt) · [DesktopInformationStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/DesktopInformationStore.kt) · [YeonsikBundle.kt L52-69](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/YeonsikBundle.kt#L52-L69) · [ReceiptDatabaseMigrationTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/androidTest/java/com/pricetrace/receiptscanner/storage/ReceiptDatabaseMigrationTest.kt) · [AndroidManifest.xml L7](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/AndroidManifest.xml#L7)

<a id="parse-10"></a>
### PARSE-10 · 처방 공유 임시본의 수명 검증

**P1 · Codex · 난이도 중**　고유+중복 예상
중복 제거 키 `handoff.private-cache` · TALA 수신 경계 · LATO와 구별

| 항목 | 판정 |
|---|---|
| 현재 구현 | 명시적 수신 패키지와 읽기 URI 권한을 쓴다. 캐시 파일을 쓴 뒤 사진 25 MiB·JSON 1 MiB를 확인한다. 해당 함수에서 실패·기간 만료 시 정리를 확인하지 못했다. |
| 문제 | 전달 실패 후 민감 임시본이 남을 수 있고 즉시 삭제하면 상대 앱이 늦게 읽을 때 실패한다. |
| 재사용 대상 | PARSE→TALA Android. 다른 FileProvider 공유는 절차만 참고한다. |
| 권장 방식 | **문서·패턴** — 실패·취소·지연 읽기·만료별 정리 규칙을 문서로 공유한다. 실제 파일 처리는 앱 내에 둔다. |
| 선행 조건 | 수신 패키지와 읽기 완료 시점, 승인된 보관 기간 정의. |
| 기대 효과 | 원본 보관과 외부 공유용 사본의 수명을 분리한다. |
| 데이터·보안·회귀 위험 | 처방 사진 잔존, 범위 밖 URI 노출, 수신 전 조기 삭제. |
| 완료 조건과 검증 | 합성 파일로 한도 경계, 미설치, 읽기 지연, 앱 재시작, 만료를 재현한다. 허용 시간 내 수신 성공, 만료 후 임시본 0개, 쓰기 권한 없음, 원본 해시 동일을 확인한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 TALA
[InformationArchiveActivity.kt L45-68](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/InformationArchiveActivity.kt#L45-L68) · [file_paths.xml](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/res/xml/file_paths.xml) · [AndroidManifest.xml L29-36](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/AndroidManifest.xml#L29-L36) · [AndroidInformationStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/information/AndroidInformationStore.kt) · [HEALTH_PRESCRIPTION_HANDOFF.md](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/HEALTH_PRESCRIPTION_HANDOFF.md)

<a id="parse-11"></a>
### PARSE-11 · OCR·AI 후보의 근거와 검수 비용 평가

**P2 · Astra · 난이도 상**　고유+도구 후보
중복 제거 키 `ocr.evidence-evaluation` · CTX는 출처 원칙만 참조

| 항목 | 판정 |
|---|---|
| 현재 구현 | ML Kit·영수증 파서·영양 파서·교정 검증기와 수정 이력 기반 평가가 있다. 영수증과 영양 모델 요청의 필터와 예산은 다르다. 검수로 발견한 오류는 전체 오류율의 하한이다. |
| 문제 | 현재 자료만으로 파서나 모델 변경이 실제 검수 비용과 놓친 오류를 줄였는지 판단하기 어렵다. |
| 재사용 대상 | PARSE의 두 파이프라인. 다른 제품이 OCR 엔진을 직접 호출한다는 근거는 없다. |
| 권장 방식 | **제품 유지** — 같은 입력의 OCR 원문·파서·모델 제안·사용자 결과를 구분하는 로컬 평가 규격부터 만든다. 두 번째 생산자가 생기면 평가 도구만 분리 검토한다. |
| 선행 조건 | 02의 전송 기준, 익명 합성 자료와 승인된 전사 정답, 파서·프롬프트 버전 고정. |
| 기대 효과 | 근거 없는 보정과 수동 편집 비용을 비교해 핵심 품질 개선 순서를 정한다. |
| 데이터·보안·회귀 위험 | 정답 편향, 민감 표본 유출, 금액·단위 오교정, 모델 제안과 관측 혼동. |
| 완료 조건과 검증 | 영수증·라벨별 기준선과 변경안을 같은 표본에서 비교한다. 필드 오류·누락·CER·수정 횟수·검수 시간 중앙값·표본 수를 분리하고 근거 없는 자동 확정 0건을 검사한다. 합성 수치를 실측으로 사용하지 않는다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[MlKitReceiptOcrEngine.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/ocr/MlKitReceiptOcrEngine.kt) · [ReceiptParser.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/parser/ReceiptParser.kt) · [NutritionLabelParser.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/nutrition/NutritionLabelParser.kt) · [ReceiptCorrectionPolicy.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/correction/ReceiptCorrectionPolicy.kt) · [NutritionCorrectionRequestFactory.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/nutrition/NutritionCorrectionRequestFactory.kt) · [NutritionCorrectionPolicy.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/main/java/com/pricetrace/receiptscanner/nutrition/NutritionCorrectionPolicy.kt) · [ReviewAccuracy.kt L125](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/domain/ReviewAccuracy.kt#L125) · [ReviewAccuracyCalculatorTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/receipt-scanner/src/test/java/com/pricetrace/receiptscanner/domain/ReviewAccuracyCalculatorTest.kt) · [ACCURACY_EVALUATION.md](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/ACCURACY_EVALUATION.md)

<a id="parse-12"></a>
### PARSE-12 · API 실패 분류와 재시도 안내 대조

**P2 · Codex · 난이도 중**　중복 예상
중복 제거 키 `transport.error-taxonomy` · 06의 오류 입력 · BE 클라이언트 참고

| 항목 | 판정 |
|---|---|
| 현재 구현 | Nutrition·가격·Evidence별 HttpURLConnection 전송기가 있다. 정보 전달은 상태 코드를 구분하지만 journal은 예외를 RETRY_REQUIRED로 기록한다. |
| 문제 | 권한·입력·동일 ID 충돌과 결과 미확인을 한 재시도 동작으로 처리할 위험이 있다. |
| 재사용 대상 | PARSE의 여러 gateway. 타 언어는 상태표 재사용 후보. |
| 권장 방식 | **문서·패턴** — 공통 실패 의미와 사용자 조치를 표로 합의한다. RPC별 오류 본문·재시도 가능성은 해당 adapter가 판단한다. |
| 선행 조건 | 06의 중복 방지 키와 07의 갱신 범위 확인. |
| 기대 효과 | 불필요한 재시도를 줄이고 복구 가능한 실패를 구별한다. |
| 데이터·보안·회귀 위험 | 중복 쓰기, 무한 갱신, 원문 오류 노출, 취소 오분류. |
| 완료 조건과 검증 | 모의 400/401/403/409/422/429/5xx·타임아웃·취소를 주입한다. 충돌은 정정, 권한은 재확인, 모호한 성공은 조회 우선, 취소는 전파, 무제한 재시도 0건을 검증한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[NutritionHttpTransport.kt L23-45](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptocr/fitness/NutritionHttpTransport.kt#L23-L45) · [PriceObservationHttpTransport.kt L23-47](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptocr/pricetrace/PriceObservationHttpTransport.kt#L23-L47) · [EvidenceArchive.kt L198-222](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/EvidenceArchive.kt#L198-L222) · [InformationDeliveryGateway.kt L136-160](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationDeliveryGateway.kt#L136-L160) · [InformationDeliveryJournal.kt L28-41](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationDeliveryJournal.kt#L28-L41) · [InformationDeliveryTest.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/test/java/com/pricetrace/receiptscanner/information/InformationDeliveryTest.kt)

<a id="parse-13"></a>
### PARSE-13 · 개인정보를 뺀 장애 진단 형식

**P2 · Codex · 난이도 중**　중복 예상
중복 제거 키 `diagnostics.redaction` · GH와 별도 · 운영 수집 제외

| 항목 | 판정 |
|---|---|
| 현재 구현 | 로컬 전송 journal에 계정 ID·메일·origin이 저장된다. projection에는 lastError·metadata가 있다. 지정한 원격 장애 SDK 연동은 검색 범위에서 확인되지 않았다. |
| 문제 | 현지 이력을 그대로 공유하면 개인정보가 따라갈 수 있다. 전송 단계와 장애 원인은 구별해야 한다. |
| 재사용 대상 | PARSE 양 플랫폼, 다른 앱은 최소 필드 규칙만 후보. |
| 권장 방식 | **계약·Schema** — 상태·단계·오류 코드·시도 횟수만 허용하는 진단 형식을 제안한다. 원래 journal은 제품에 두고 중앙 수집은 보류한다. |
| 선행 조건 | 12의 분류, 보존 기간·대상·공유 동작 합의. |
| 기대 효과 | 지원에 필요한 사례를 재현하면서 개인정보 노출을 줄인다. |
| 데이터·보안·회귀 위험 | 사용자 재식별, 토큰·원문·경로 유출, 과도한 삭제로 진단 불가. |
| 완료 조건과 검증 | 가짜 메일·식별자·토큰·본문·경로가 든 오류를 넣어 출력 금지값 0건과 단계별 재구성 가능 여부를 확인한다. 외부 자동 업로드 0건. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`**
[InformationDeliveryJournal.kt L57-65](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/InformationDeliveryJournal.kt#L57-L65) · [IngestionModels.kt L1284-1299](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/IngestionModels.kt#L1284-L1299) · [ReviewAccuracyReportJson.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/export/ReviewAccuracyReportJson.kt) · [PRIVACY_BOUNDARIES.md](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/docs/PRIVACY_BOUNDARIES.md)

<a id="parse-14"></a>
### PARSE-14 · 플랫폼별 의미 색상 차이 관리

**P3 · Codex · 난이도 하**　중복 확인
중복 제거 키 `design.semantic-colors` · 통합 관제 디자인 지침 참조

| 항목 | 판정 |
|---|---|
| 현재 구현 | 두 OcrSemanticTokens 파일의 diff는 package와 desktop 전용 payment 색상이다. 화면과 입력 방식은 플랫폼별로 다르다. |
| 문제 | 공통 색 일부가 한쪽만 바뀌어 상태 의미가 달라질 수 있다. |
| 재사용 대상 | PARSE Android와 Desktop. 다른 앱의 동일 컴포넌트 소비는 미확인. |
| 권장 방식 | **문서·패턴** — 공통 키와 예외 목록만 문서화한다. 추가 소비자와 독립 배포 필요가 생길 때 토큰 파일을 검토한다. |
| 선행 조건 | 라이트·다크 테마의 상태 정의와 플랫폼 예외 확인. |
| 기대 효과 | 낮은 비용으로 검수 화면의 경고·성공 표시를 맞춘다. |
| 데이터·보안·회귀 위험 | 대비 저하, 플랫폼 고유 상태 표현 손실. |
| 완료 조건과 검증 | 공통 키·색상 차이 0건 또는 사유 기록, payment 예외 유지, 양쪽 라이트·다크의 경고·비활성 상태 확인. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[app/OcrSemanticTokens.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/OcrSemanticTokens.kt) · [desktop-app/OcrSemanticTokens.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/OcrSemanticTokens.kt) · [ReceiptOcrTheme.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/ReceiptOcrTheme.kt) · [CollectorDesignSystem.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/CollectorDesignSystem.kt)

<a id="parse-15"></a>
### PARSE-15 · 보관함 검색 수요와 기준선 확인

**P3 · Codex · 난이도 하**　고유
중복 제거 키 `archive.search-baseline` · CTX와 분리 · 임베딩 보류

| 항목 | 판정 |
|---|---|
| 현재 구현 | 저장된 식별 연결과 진료 장소에 검색 경로가 있다. 전체 보관함을 대상으로 한 임베딩·벡터 인덱스는 검색 범위에서 확인되지 않았다. |
| 문제 | 식별 대상 찾기와 개인 원문 다시 찾기를 섞으면 불필요한 색인과 외부 노출이 생긴다. |
| 재사용 대상 | PARSE 보관함만 가설. 타 제품 수요 미확인. |
| 권장 방식 | **제품 유지** — 검색 실패 사례가 생기면 로컬 문자열·필터 기준선부터 측정한다. 현 단계에서 벡터 DB나 공용 검색 API를 만들 근거가 없다. |
| 선행 조건 | 사용자 검색 시나리오, 승인된 합성 자료, 소유자·삭제 범위. |
| 기대 효과 | 저비용 검색으로 해결 가능한 문제와 실제 의미 검색 수요를 구분한다. |
| 데이터·보안·회귀 위험 | 삭제 후 색인 잔존, 다른 계정 결과 노출, 민감 원문 반출. |
| 완료 조건과 검증 | 이름·날짜·금액·오탈자 질의의 상위 5개 적중과 응답시간을 기록한다. 삭제·계정 전환 후 노출 0건, 외부 요청 0건. 미충족 사례가 없으면 종료한다. |

**Yeon-sik/PARSE @ `81c017f971fd3427d57a13c1c65be656570bb233`** · 관련 참조 통합 관제
[CarePlaceGateway.kt L31-35](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/information/CarePlaceGateway.kt#L31-L35) · [SavedIdentityConnections.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/core/src/main/java/com/pricetrace/receiptscanner/ingestion/SavedIdentityConnections.kt) · [AndroidInformationStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/app/src/main/java/com/pricetrace/receiptocr/information/AndroidInformationStore.kt) · [DesktopInformationStore.kt](https://github.com/Yeon-sik/PARSE/blob/81c017f971fd3427d57a13c1c65be656570bb233/desktop-app/src/main/kotlin/com/yeonsik/ingestion/desktop/DesktopInformationStore.kt)

## 6. 첫 신규 Astra 계약에 넣을 범위

**PARSE-06의 최소 실험**은 합성 V5 외식 문서 한 건과 후보 두 개, 가짜 PRIC·LUCA·TERON 수신기, Android·Desktop 저장 경로로 제한한다. 첫 검증은 PRIC 승인 성공 후 로컬 기록 직전 강제 종료다. 같은 계정의 재시작과 다른 계정의 재시작을 비교한다.

- **입력** — 고정 SHA, 기존 V5 fixture, 승인 스냅샷·지문·원격 응답, 04·07에서 확인한 키와 계정 규칙.
- **산출물** — 저장 시점별 전이표, 기대하는 원격 효과 수, 실패 재현 자료, 두 플랫폼 결과 차이, 기존 테스트로 이미 보장되는 범위.
- **중단 기준** — 승인 없는 쓰기, 사용자 불일치, 다른 후보의 권한 승계, 성공 여부를 알 수 없는 요청의 무조건 재전송이 한 건이라도 있으면 확대를 중단한다.
- **제외** — 신규 서버·계정 통합·실데이터·운영 SQL·공통 패키지·제품 간 소유권 이전. 기존 BE·ID·SYNC·CTX의 승인과 호스트 선택은 관제탑에 남긴다.

이 문서는 설계 후보와 검증 기준만 제시한다. 실제 작업 발송·PR 변경·배포 승인·정책 확정은 수행하지 않았다.
