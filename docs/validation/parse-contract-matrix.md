# PARSE-05 · information-record.v1 판정 대조

2026-12-13 KST · **총 245개 판정 일치**. 구조화 29개와 원문 20개를 구현 5종에 각각 적용했다. 불일치 0건, 미실행 0건이다. 거부가 예상된 사례에서 거부하면 성공이다.

| 구현 | 대조 기준 SHA | 실제 실행 경로 |
|---|---|---|
| PARSE | `81c017f971fd3427d57a13c1c65be656570bb233` | core의 Kotlin InformationRecordCodec |
| TERON | `3508d412bc4776e82693a3edf2284a61c4948dc9` | Kotlin InformationRecord.kt를 격리 테스트 소스로 컴파일 |
| LUCA | 비공개 | TypeScript · Node 22, Zod 4.4.3 |
| PRIC | `6c74baf9b1f64ba7ba64ce07af88e03e3b40b19c` | src/domain/information-record.ts · Node 22, Zod 3.24.3 |
| TALA | 비공개 | Dart |

PRIC은 로컬 `0062cd4`에서 추출했다. 대조 기준의 코덱 blob `c88c5a6b8eba82f73a90449f7313aa0375c8a253`과 계약 파일 3건이 동일한 것을 확인했다. TypeScript의 Zod import는 해당 프로젝트에 설치된 모듈 경로로 연결했다. 각 제품의 전체 빌드·통합 시험을 재실행한 것은 아니다.

## 검증 절차

1. 격리 위치에 각 Git 버전의 `contracts/information-record.v1.*` 3개를 복사한다. PARSE에서 `node scripts/verify-information-contract-mirrors.mjs <TERON 경로> <LUCA 경로> <PRIC 경로> <TALA 경로>`를 실행한다. 계약 문서의 CRLF·끝 개행만 바꾼 경우 통과했고 내용 한 곳을 바꾸면 실패했다.
2. cases.json과 raw-cases.json에서 accepted와 rejected 순으로 읽는다. 구조화 사례에는 record, 원문에는 text를 그대로 사용한다. 원문을 미리 일반 JSON으로 다시 쓰면 중복 키가 사라질 수 있다.
3. Kotlin은 두 구현의 `InformationRecordCodec.decode`, TypeScript는 `parseInformationRecord`와 `parseInformationRecordText`, Dart는 `InformationRecord.parse`를 호출했다. TS와 Dart에는 구조화 입력의 owner_app 또는 원문 사례의 owner도 전달했다. 아래 표는 각 호출의 실제 수용·거부를 기록한다. 예외의 유형이나 거부 사유가 모든 구현에서 같은지까지 비교하지 않았다.

| 형식 | 사례 | 기대 | PARSE | TERON | LUCA | PRIC | TALA |
|---|---|---|---|---|---|---|---|
| 구조화 | `fitness-typed-values` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 구조화 | `cashos-typed-values` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 구조화 | `pricetrace-typed-values` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 구조화 | `healthtrace-typed-values` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 구조화 | `wrong-schema` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `unknown-root-field` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `wrong-owner-type` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `foreign-field-owner` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `numeric-decimal` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `exponent-decimal` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `leading-zero-decimal` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `string-boolean` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `impossible-calendar-date` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `missing-offset` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `impossible-calendar-time` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `duplicate-fields` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `missing-source-reference` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `duplicate-source-reference` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `duplicate-sources` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `null-optional` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `file-without-hash` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `credential-url` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `file-url` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `unit-on-text` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `missing-value` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `confidence-outside-range` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `confidence-string` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `blank-title` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 구조화 | `self-correction` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `fitness-same-key-separate-objects` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 원문 | `cashos-same-key-separate-objects` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 원문 | `pricetrace-same-key-separate-objects` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 원문 | `healthtrace-same-key-separate-objects` | 수용 | 수용 | 수용 | 수용 | 수용 | 수용 |
| 원문 | `fitness-duplicate-nested` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `fitness-escaped-duplicate` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `fitness-duplicate-in-array` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `fitness-duplicate-root` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `cashos-duplicate-nested` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `cashos-escaped-duplicate` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `cashos-duplicate-in-array` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `cashos-duplicate-root` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `pricetrace-duplicate-nested` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `pricetrace-escaped-duplicate` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `pricetrace-duplicate-in-array` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `pricetrace-duplicate-root` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `healthtrace-duplicate-nested` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `healthtrace-escaped-duplicate` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `healthtrace-duplicate-in-array` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |
| 원문 | `healthtrace-duplicate-root` | 거부 | 거부 | 거부 | 거부 | 거부 | 거부 |

공통 자산은 현재의 계약과 사례로 유지한다. 소비 언어마다 파싱·표현 방식이 다르므로 이 결과만으로 새 런타임 패키지나 별도 서버를 도입할 근거는 없다.
