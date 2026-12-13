# PARSE 공용화 후보 15건 · 실행 결과

2026-12-13 KST · Yeon-sik/PARSE · `feat/parse-release-public` · 기준 main `81c017f971fd3427d57a13c1c65be656570bb233`

**최우선 결정은 PARSE-03의 본문 무결성 보장 방식이다.** 격리 DB에 새로운 수정 순번과 형식만 맞춘 지문을 넣자 저장됐다. 같은 순번의 중복 거부는 이 문제를 해결하지 못한다. [SQL 대조표와 재현 절차](./parse-owner-check.md)에 근거를 남겼다. 원격 DB, 소유자, 배포 환경을 변경하지 않았다.

[초기 감사](PARSE-audit.md) · [작업 후보 JSON](PARSE-candidates.json) · [실행 결과 JSON](PARSE-task-results.json)

각 결과는 원격 반영 전 로컬 검증 시점을 기준으로 한다. 비공개 저장소의 커밋 식별자와 내부 링크는 공개 자료에서 제외했다.

## 통합 관제탑 결정 순서

1. **P0 · 증빙** — 지문을 계산할 대상 바이트와 검증 주체를 정한다. 변조·순서·유니코드 변형에 대한 공통 사례와 구자료 보존 방침을 승인한 뒤 신규 순번의 위조 거부를 확인한다.
2. **P1 · 재시도와 복원** — 전용 제출의 최초 계정·프로젝트와 승인 지문을 연결할 방식을 결정한다. 이전 기록이 불분명하면 소유자 재확인 후 수신증을 대조한다. 검토함의 재전송 보호와 분리해 판정한다.
3. **P2 · OCR 품질** — 실제 자료 사용 동의, 정답 전사와 검수 시간 수집 방식을 확정하기 전에는 합성 수치로 모델이나 비용을 선정하지 않는다.
4. **P3 · 검색** — 단순 문자열 검색은 오탈자에서 실패했다. 실제 실패 빈도를 확보하기 전에는 임베딩 서버나 공용 검색 패키지를 만들지 않는다.

## 작업별 인수 판정

‘로컬 통과’는 해당 행에서 제시한 근거에 한정된다. 운영 승인, 원격 CI 성공, 모든 장치 검증을 의미하지 않는다.

| ID · 우선순위 · 권장 담당 | 작업과 근거 | 확인한 결과 | 남은 조건·한계 | 관련 로컬 커밋 |
|---|---|---|---|---|
| PARSE-01 · P0 · Codex | [release에 개인 설정이 들어가는 경로 분리](../../scripts/verify-android-build-boundary.py) | **로컬 통과** · 배포 빌드에서 개인 설정 주입을 분리했다. 합성값 유무에 따른 release BuildConfig 동일, APK 356개 항목과 Gradle 출력의 표식 0건. debug 합성 세션·키 보존 확인. | 이전 단계에서 축소 빌드 기동을 확인했다. 마지막 변경 이후에는 정적 산출물만 재검증했다. 실제 서명·설치 계정은 미검증. | `535e6c5` `22acf58` `5d65ae6` |
| PARSE-02 · P0 · Codex | [Gemini 전송 고지와 요청 본문 일치 검증](../../docs/PRIVACY_BOUNDARIES.md) | **로컬 통과** · 영수증과 라벨 요청의 허용 필드·수량, 민감값, 이미지 겹침을 검사한다. 로컬 문서 ID는 본문에서 제외했다. 모의 HTTP, 잘못된 요청 차단, 미확정 후보와 합성 영역 검사 통과. | 인식에서 누락된 글자의 픽셀과 실제 서비스 로그까지 무노출을 보장하지 않는다. 실제 API 호출 0건. | `ca1f3fa` |
| PARSE-03 · P0 · Astra | [증빙·수정 이력의 소유자 및 마이그레이션 대조](./parse-owner-check.md) | **P0 결정 필요** · 증빙 SQL 4개와 영양 링크 SQL 1개를 격리 적용했다. 본인·타인·익명·다른 부모·중복·형식 위반 정책을 확인했다. 새 순번에서 본문과 무관한 지문이 허용됐다. | 무결성 판정 주체와 해시 규칙 확정 후 새 순번 위조 거부 검증이 필요하다. 운영·스테이징 적용 이력은 미확인. | `8641661` |
| PARSE-04 · P0 · Codex | [이슈 #35의 잔여 호환성 판정](./parse-recovery.md) | **부분 검증** · 4개 분기 비교 및 기존 통합 판정, 후보 A/B 회귀, 구버전 debug 덮어 설치에서 DB 7개 테이블·파일·합성 세션 일치. 구 GitHub 링크 6건 정정. | 실제 PRIC 계정과 사용자 서명 설치의 인수 확인이 남았다. 이슈 #35의 원격 상태는 변경하지 않았다. | `e283254` `56fbfd2` |
| PARSE-05 · P1 · Codex | [5개 저장소의 v1 계약 적합성 결과 통합](./parse-contract-matrix.md) | **로컬 통과** · 5종 구현 각각 29개 구조화·20개 원문 판정 일치. 의도적 내용 변경 실패, CRLF·파일 끝 개행 허용. | 코덱 수준 비교다. 제품별 전체 CI와 예외 메시지 동일성은 범위 밖이다. | `4e9d27e` |
| PARSE-06 · P1 · Astra | [승인된 문서의 부분 성공·복구 규칙 검증](./parse-recovery.md) | **결정 필요** · Room과 desktop에서 응답 유실·저장 직전 실패·다른 소유자 거절을 재생했다. 모의 수신기에서 승인 전 쓰기 0건, 재시도 논리 효과 1회, 무관한 성공 상태 보존. | 전용 경로 최초 대상 계정 저장과 구자료 처리 정책, 수신 측 중복 방지 계약이 필요하다. 동일 계정 보장은 모의 수신기 범위다. | `e283254` |
| PARSE-07 · P1 · Codex | [수신 계정과 재인증 경계 테스트](./parse-delivery.md) | **로컬 통과** · 검토함 전송 시 서버·계정·토큰 변경과 로그아웃을 재검사한다. 동일 프로세스의 복수 게이트웨이가 인증 저장과 변경을 조율한다. | 이미 시작된 요청 취소와 프로세스 간 원자성, 별도 전용 전송에는 적용되지 않는다. | `cfd8a21` |
| PARSE-08 · P1 · Codex | [검사 누락과 로컬 초기화 덮어쓰기 방지](../../scripts/check-android-invariants.py) | **로컬 통과** · CI 준비 시 기존 .env를 보존한다. scanner 단위 시험을 CI 명령에 포함했다. 임시 복사본에서 의도적 scanner 실패 시 명령 종료 코드 1. Room 필터에 복구 시험 추가. | GitHub Actions는 실행하지 않았다. 병합 시 별도 CI 변경과 조율한다. | `601ed2d` `e283254` |
| PARSE-09 · P1 · Astra | [원문·수정 이력·전송 상태 복원 설계](./parse-recovery.md) | **설계·모의 검증** · v1 복사본 이전, v14 상태·승인 지문, desktop 원본과 첨부·이력·절단 거부 및 번들 손상 검증. 복구 제외 자료와 중단 기준을 명시했다. | 통합 백업 도구나 로그인 키 복구는 범위 밖이다. 실데이터 복구와 전용 계정 재연결 정책은 미검증. | `e283254` |
| PARSE-10 · P1 · Codex | [처방 공유 임시본의 수명 검증](../../docs/HEALTH_PRESCRIPTION_HANDOFF.md) | **부분 검증** · 처방 사본의 파일별 무작위 이름, 용량 제한, 15분 만료, 읽기 전용 처리와 취소·실패 정리를 적용했다. 정상 전달 후 만료·재시작을 모사해 원본 SHA-256 불변을 확인했다. | 15분은 임시 정책이다. 앱 중단 시 물리 삭제는 다음 시작에 재개한다. 실제 타 앱 전달과 최종 Intent 계측 추가분은 미실행. | `5de07a8` `4d16966` |
| PARSE-11 · P2 · Astra | [OCR·AI 후보의 근거와 검수 비용 평가](./parse-ocr-evaluation.md) | **합성 기준선** · 영수증·라벨 각 3종의 기준과 오류 주입을 비교했다. 기준 오류 0건, 변경 입력 각각 오독 2·누락 2. 자동 확정 0건. | 검수 시간은 모의값이다. 실제 이미지·AI의 품질 판단은 승인된 정답셋과 실측 시간 자료가 필요하다. | `a1eae14` |
| PARSE-12 · P2 · Codex | [API 실패 분류와 재시도 안내 대조](./parse-delivery.md) | **로컬 통과** · 400·401·403·409·422·429·5xx·타임아웃·취소를 구분한다. 불확실한 재시도는 기존 수신 기록 조회부터 실행한다. | 자동 반복 제출은 없다. 실제 서버 중복 방지는 수신 측 계약에 의존한다. | `cfd8a21` |
| PARSE-13 · P2 · Codex | [개인정보를 뺀 장애 진단 형식](./parse-delivery.md) | **로컬 통과** · 상태·단계·고정 오류 코드·시도 횟수만 진단 JSON으로 허용한다. 민감 표식 제외와 취소 전파를 확인했다. | 외부 자동 수집 0건. 로컬 저널 원본은 개인정보가 포함되어 공유 대상에서 제외한다. | `cfd8a21` |
| PARSE-14 · P3 · Codex | [플랫폼별 의미 색상 차이 관리](../../scripts/check-android-invariants.py) | **로컬 통과** · Android·desktop 공통 라이트·다크 토큰과 경고·비활성 상태 정의를 대조했다. desktop payment 예외를 유지했다. | 소스 정의 비교다. 실제 화면 대비와 접근성의 시각 검사는 포함하지 않았다. | `601ed2d` |
| PARSE-15 · P3 · Codex | [보관함 검색 수요와 기준선 확인](../../app/src/test/java/com/pricetrace/receiptocr/information/ArchiveSearchBaselineTest.kt) | **합성 기준선** · 100건 제목 부분 일치 검색에서 이름·날짜·금액 상위 5개 적중, 오탈자 미적중. 삭제 및 다른 저장 루트에서 결과 0건. | 저장 루트 전환은 로그인 전환 모사다. 실수요는 미확인이다. 사용자용 검색이나 임베딩을 추가하지 않았다. | `a1eae14` |

## 실행 근거

| 범위 | 결과 | 증거의 한계 |
|---|---|---|
| 로컬 Gradle XML | core 418/420, desktop 121/124, scanner 181/181, app 168/168. 총 **888 통과 · 5 건너뜀 · 0 실패** | 전체 마지막 실행 결과에는 Gradle이 재사용한 변경 없는 태스크 결과도 포함한다. |
| 빌드 | debug APK 및 app·scanner 계측 APK 생성, release 합성 설정 검사 통과 | 최종 APK의 설치·배포 검증은 하지 않았다. |
| Android API 34 중간 빌드 | Room 6건, 앱 13건 통과. 별도 합성 debug 덮어 설치에서 Room 13→14 보존 확인 | 최종 화면 고지·공유 Intent 분리와 추가 계측 검사는 컴파일만 확인했다. 실제 수신 앱과 통신하지 않았다. |
| 로컬 CI 검증 | 초기화·테마 2건 통과, 임시 복사본에서 scanner 고의 실패 전파 확인 | 원격 워크플로 실행 없음 |
| 검색 | 합성 100건, 이름 36.943 ms·날짜 37.008 ms·금액 32.118 ms 적중, 오탈자 36.313 ms 미적중 | 각 1회, 매번 저장소 snapshot 재생성 포함. 사용자 체감 지연이나 통계 분포로 일반화할 수 없다. |

건너뛴 시험은 `PriceTraceBrandLiveSmokeTest`, `InformationDeliveryLiveTest`, `DesktopApprovedCheckpointRecoveryTest`, `DesktopApprovedReceiptNutritionLinkTest`, `DesktopCheckpointRemoteIntegrationTest` 각 1건이다. 실제 계정 또는 별도 승인 자료가 필요한 결과를 합성 테스트로 대체 판정하지 않는다.

## 재검증 명령

JDK·Android SDK와 빌드 의존성이 준비된 별도 시험 복사본에서 실행한다. 개인 설정이 없는 복사본에만 debug용 합성 설정을 만든다. 아래 명령에는 기기 실행이나 외부 제출이 없다. 격리 DB와 여러 저장소 비교는 각각 [소유자 검사](./parse-owner-check.md)와 [계약 사례별 대조](./parse-contract-matrix.md)를 참고한다.

```powershell
if (Test-Path -LiteralPath .env) { throw 'Use a clean test checkout' }
python .github/prepare-ci-env.py
if ($LASTEXITCODE -ne 0) { throw 'Synthetic setup failed' }
python scripts/check-android-invariants.py
.\gradlew.bat --offline :core:test :desktop-app:test :app:testDebugUnitTest :receipt-scanner:testDebugUnitTest
.\gradlew.bat --offline :app:assembleDebug :app:assembleDebugAndroidTest :receipt-scanner:assembleDebugAndroidTest
python scripts/verify-android-build-boundary.py --offline
```
