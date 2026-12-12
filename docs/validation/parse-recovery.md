# PARSE 구매 검수와 복구 검증

2026-12-13 KST · 기준 `Yeon-sik/PARSE` main `81c017f971fd3427d57a13c1c65be656570bb233`. 이 문서는 합성 재현 절차와 판정 기준을 기록한다. 운영 계정, 실데이터, 서명된 제품 업그레이드는 시험 대상에서 제외했다.

## PARSE-04 · 이슈 #35의 분기 판정

| 과거 분기와 끝 커밋 | main 쪽 근거 | 판정 |
|---|---|---|
| feat/ocr-v5-purchase-authority-recovery · `a81b354` | 공통 조상 `97fb78b`와 전체 tree `5f1cde79cae7212e3ebbf28180b68f59632c7166` 일치 | 분기 끝의 파일 순변경 0개 |
| feat/ocr-v5-restaurant-purchase · `1cc88bb` | `9cebed8`의 조상이다. 그 후 지점·옵션 보완과 환경 예시 변경이 이어졌다. | 아래 분기와 함께 검증한다. 기존 변경을 합산하거나 과거 상태로 되돌리지 않는다. |
| feat/preserve-restaurant-branch · `9cebed8` | main 이력의 `c62e030`과 전체 tree `1c21002b311cc1fbeb830883d274169dc7856a17` 일치 | 당시 전체 파일 상태가 통합된 근거다. 이후 수정을 포함한 최종 동작은 테스트로 판단한다. |
| feat/pricetrace-brand-resolution · `250cc75` | main의 조상이다. PR #36에 문서별 후보 권한과 재시작 검사가 포함됐다. | 병합 대상에서 제외하고 수정한 후보 B가 기존 후보 A의 권한을 바꾸지 않는지 검사한다. |

같은 checkout에서 `git rev-parse '9cebed8^{tree}' 'c62e030^{tree}' 'a81b354^{tree}' '97fb78b^{tree}'`로 두 쌍을 대조한다. `git merge-base --is-ancestor 1cc88bb 9cebed8`, `git merge-base --is-ancestor c62e030 81c017f`, `git merge-base --is-ancestor 250cc75 81c017f`는 모두 종료 코드 0을 기대한다. 분기 삭제나 일괄 cherry-pick은 필요하지 않다.

- 지점·옵션과 검수 무효화는 core의 `RestaurantBranchSourceTest`, `StructuredPurchaseOptionsTest`, V5 영양·소유자 확인은 `YeonsikOcrV5Test`, `OwnerConfirmedPurchaseRecoveryTest`가 담당한다.
- 후보 A 유지·B 수정은 `MultiCandidateAuthorityTest`, `MultiCandidateAuthorityPersistenceTest` 및 `MultiCandidateAuthorityRoomTest`에서 확인한다. 새 재현 절차에는 실제 상품·계정·식사 데이터를 넣지 않는다.
- Android 표시 이름은 PARSE다. desktop 창은 Yeonsik Collector, 패키지는 Yeonsik Ingestion Console로 유지된다. 두 소개 문서의 GitHub 링크 6건을 PARSE로 변경했다. README·docs·두 앱의 main 소스에서 이전 GitHub 경로 참조가 0건임을 확인했다. 링크 대상 웹페이지의 응답은 별도로 판정한다.
- 과거 `d222456`(v18)과 이번 작업 중 빌드(v20)의 debug 인증서와 앱 ID가 동일한 조건에서 덮어 설치했다. 합성 scan_sessions와 receipt_pages 각각 1행, review_edits·price_observation_queue·ingestion_sessions·ingestion_projections·ingestion_attachments 각 0행을 DB 본체와 WAL에서 함께 읽었다. Room 13→14 양쪽의 무결성 검사와 7개 결과 비교, 원본 PNG의 SHA-256(`843419e53837b1c26fde268a040f62ba1a3a901d512fca0b8c3c3f10f30c41a0`), 합성 키·영양 계정·갱신 토큰 복호화 검사가 통과했다. 실제 사용자 서명·기기·계정이나 PRIC V2 실수신은 확인하지 않았다.

## PARSE-06 · 명시적 재시도와 상태 전이

`core/src/recoveryTest/kotlin/ProjectionRecoveryScenario.kt`를 desktop-app의 test와 receipt-scanner의 androidTest에서만 컴파일한다. 동일한 `examples/yeonsik-ocr.v5.restaurant-purchase.example.json`을 읽고, 운영 전송기 대신 요청 키별 한 번만 반영하는 메모리 수신기를 연결한다. 이 입력에서는 LUCA 결제가 PRIC 결과와 독립이고, TERON 영양은 PRIC 승인에 의존한다. 다른 문서의 순서는 `CanonicalProjectionPlanner.dependenciesFor`를 따른다.

| 중단 지점 | 저장된 상태와 재시작 기대값 | 검증 방법 |
|---|---|---|
| 사용자 승인 전 | 원격 요청 0건 | 대상 셋을 명시하여 제출한 뒤 수신기 호출 수 확인 |
| 승인과 결제 성공 후 PRIC 응답 유실 | LUCA UPLOADED, PRIC FAILED, 영양 전송 보류 | 수신기는 PRIC 효과를 기록한 직후 재시도 가능한 실패를 반환한다. |
| PRIC 수락 후 로컬 성공 저장 직전 | 계류 상태 PENDING, 시도 횟수 1, 전송 키와 지문 유지 | 저장소를 감싼 테스트 객체가 UPLOADED 저장 직전에 예외를 낸다. 프로세스 강제 종료나 전원 장애는 시뮬레이션하지 않는다. |
| 저장소 재개방 | 승인 지문·결제 상태 보존, 추가 원격 쓰기 0건 | Room을 닫고 새 연결을 만들거나 DesktopSessionStore를 새로 만든다. 저장 형식으로 직렬화한 문서를 다시 디코딩한다. |
| 같은 문서의 미승인 초안으로 재시도 | 추가 요청 0건 | 외부 내보내기용 `encode`는 승인 정보를 제외한다. 검수 스냅샷은 내부 저장용 `encodePersisted`로 별도 파일에 기록하고 다시 읽는다. |
| 사용자 재시도 | PRIC 요청 2회에 효과 1건, LUCA와 영양은 각 1건 | 재시도 전후 payload·키·지문 비교, 같은 문서를 다시 제출해 추가 요청 0건 확인 |
| 수신기가 계정 불일치 거절 | PRIC BLOCKED, 검토 필요, 영양 요청 0건 | 재시도에 비재시도성 거절을 주입하고 다시 열어도 성공한 결제를 재전송하지 않는지 확인 |

**소유자 검증 한계** — 위 모의 서비스는 거절 결과를 주입한다. 전용 전송의 `IngestionSession`과 `ProjectionState`에는 첫 시도 시점의 프로젝트와 계정 바인딩이 없다. 수신기가 계정별로 같은 키를 별개로 허용하면 다른 계정으로의 재시도까지 한 번만 반영된다고 보장할 수 없다. 검토함 전송에서 쓰는 PreparedInformationDelivery는 별도 경로다. 불확실한 전용 요청을 복원하면 최초 소유자를 확인하기 전까지 자동 실행을 승인하지 않는다. 관제탑 ID·SYNC에서 신규·기존 자료의 대상 바인딩과 재확인 절차, 수신기 계정별 중복 방지 범위를 결정해야 한다.

## PARSE-09 · 읽기 전용 복구 목록과 연습

| 묶음 | 비교할 자료 | 복구 조건 |
|---|---|---|
| 원본과 첨부 | 원본 JSON, 첨부 ID·유형·길이·SHA-256, bundle manifest와 canonical 해시 | 누락·변조·중복 키·경로 이탈을 거부한다. 저장된 절대 경로는 새 위치 안에서만 다시 연결한다. |
| 사용자 검수 | scan_sessions, receipt_pages, review_edits 정렬 순서, 현재 초안, 수정 대기본과 부모 revision | 같은 시점의 파일과 DB를 함께 확보한다. 지문 불일치 시 승인과 전송을 중지한다. |
| 제출 상태 | ingestion_sessions, ingestion_projections, ingestion_attachments, price_observation_queue, 후보별 권한, 검토함 journal | 문서·투영·원격 ID·키·지문·시도·상태를 비교한다. 결과가 불명확하면 소유자와 원격 영수증 대조를 먼저 한다. |
| 제외 대상 | .env, 비밀번호, API 키, 로그인 토큰, Keystore 원본, 임시 공유 파일, 로그 | 새 환경에서 연결과 로그인을 다시 확인한다. 이메일과 계정 ID가 들어 있는 journal의 외부 공유는 별도 심사한다. |

1. 실제 작업자가 없는 격리 위치에 합성 자료만 생성한다. 실기기에서 열린 SQLite 본체만 복사하면 WAL의 커밋이 빠질 수 있다. 시험은 닫힌 v1 파일과 TRUNCATE 모드에서 닫힌 v14 파일을 사용한다.
2. `ReceiptDatabaseMigrationTest`는 v1 원본을 닫은 뒤 별도 이름에 복제한다. 복사본에만 1→14 이전을 적용하고 세션·수정 두 건의 시간순·기존 결제 재시도 키·상태와 원본 바이트를 비교한다. v10 시점에 과거 전송 상태를 주입한다.
3. `ProjectionRecoveryRoomTest`는 위 세 장애 사례별로 새 Room DB를 만들고 닫힌 v14 복사본의 세 테이블 행 수와 전체 전송 상태, 첨부 목록, 승인 지문을 비교한다. 실제 Android 원본 사진 파일은 이 시험에 들어 있지 않다.
4. `DesktopProjectionRecoveryTest`는 가짜 첨부의 새 경로와 SHA-256, 두 검수 편집, 원문·세션·제출 상태를 비교하고 복사본을 반으로 자른 뒤 읽기 거부와 원본 불변을 확인한다. 번들 중복 엔트리·해시·길이 위반은 별도의 `YeonsikBundleTest` 대상이다.
5. 어느 하나라도 어긋나면 복사본을 사용하지 않고 원본을 보존한다. 이 연습은 전체 앱 백업 도구, 암호화 키 이전, 운영 재시도 승인이나 실제 계정 회복의 증거가 아니다.

### 실행 범위

2026-12-13 로컬에서 `DesktopProjectionRecoveryTest` 세 건을 실행해 성공 3건, 실패 0건, 건너뜀 0건을 확인했다. 처음에는 승인본 대신 내보내기용 초안을 읽어 세 건 모두 재시도가 차단됐다. 두 문서의 차이를 명시적 거부 시험에 포함했다. Android 시험의 실행 결과는 계측 보고서에서 따로 판정한다.

격리 Android API 34에서 마이그레이션·브랜드·후보별 권한 각 1건, ProjectionRecoveryRoomTest 3건이 통과했다. 아래 명령은 JVM 합성 테스트만 선택한다.

```powershell
.\gradlew.bat :core:test --tests '*RestaurantBranchSourceTest' --tests '*StructuredPurchaseOptionsTest' --tests '*YeonsikOcrV5Test' --tests '*OwnerConfirmedPurchaseRecoveryTest' --tests '*MultiCandidateAuthorityTest' --tests '*YeonsikBundleTest' :desktop-app:test --tests '*MultiCandidateAuthorityPersistenceTest' --tests '*DesktopProjectionRecoveryTest'
```
