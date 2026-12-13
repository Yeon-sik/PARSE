# PARSE-03 · 증빙 소유자와 변경 이력 점검

**판정은 P0 보류다.** 로컬에서 다른 소유자와 잘못된 부모는 거부됐다. 그러나 새 수정 순번에서 본문과 무관한 64자리 지문이 허용됐다. 소유권 검사와 지문 형식 검사만으로 본문 무결성을 보장할 수 없다. 이 결과는 격리된 SQL 재현에 한정된다.

## 대조표

2026-12-13 KST · PARSE `81c017f971fd3427d57a13c1c65be656570bb233`의 Git blob 내용에 대한 SHA-256이다. 앞 네 파일은 `infra/evidence-supabase/migrations`, 마지막은 `integrations/fitness/supabase/migrations`에 있다. 로컬 실행은 파일의 작업 트리 줄바꿈을 사용한다.

| SQL | Git 내용의 SHA-256 | 격리 적용 | 스테이징 대조 | 운영 대조 |
|---|---|---|---|---|
| `20260912_evidence_store.sql` | `f3e36975c459c4dcb1702b92eef7865a3b41d363b2780c1d4faa13a57c33c00b` | 통과 | 미확인 | 미확인 |
| `20260912_evidence_store_followup.sql` | `b0a37e4cf2fb22fb3bb916aeda1857ca1f0d1f3224859e075f8ed88a60b95f37` | 통과 | 미확인 | 미확인 |
| `20260916_canonical_revision_store.sql` | `176180761a00af7c307079a6e3e2ac67af1162ca482be8dec2dfea810b3e8218` | 통과 | 미확인 | 미확인 |
| `20261003_fix_canonical_revision_owner_rls.sql` | `9d52e5d74373e2b6cab55c18bd02dd2a60274354a0c66ef733b0a05724667091` | 통과 | 미확인 | 미확인 |
| `20261013100505_private_ocr_purchase_nutrition_link.sql` | `6cf10761106bd58ae9408281bd86bdb2e972f23815d1ec8aa43e73bca8a04c9c` | 통과 | 미확인 | 미확인 |

- `infra/evidence-supabase/tests/canonical_revision_owner_rls.md`에 과거 부모 하위 쿼리의 이름 해석 문제와 재현 절차가 있다. 초기 정책과 수정 정책의 차이를 기존 rollback smoke에서 확인했다.
- `integrations/fitness/README.md`에 2026-10-13 영양 링크 배포 기록이 있다. 현재 환경의 이력·정책과 대조한 증거는 없다. 원격 조회·쓰기·마이그레이션 변경은 모두 0건이다.
- 연동의 두 전제 테이블과 인증·저장소는 필요한 열과 함수만 모의 구성한다. 공개 클라이언트의 JWT·PostgREST·Storage API·실제 배포 권한까지 검증하지 않는다. 각 메모리 DB는 종료 시 폐기한다.

## 로컬 재현

저장소 루트에서 실행한다. 임시 의존성은 빌드 디렉터리에만 둔다. 접속 문자열, 서버, 개인 데이터는 필요 없다.

```powershell
npm.cmd install --prefix build/rls-harness --ignore-scripts --no-audit --no-fund --no-save @electric-sql/pglite@0.6.3
Copy-Item -LiteralPath infra/evidence-supabase/tests/isolated-owner-check.mjs -Destination build/rls-harness/isolated-owner-check.mjs
node build/rls-harness/isolated-owner-check.mjs
```

| 합성 사례 | 결과 |
|---|---|
| A의 최초 수정과 같은 문서의 다음 수정 | 허용 |
| 다른 문서 부모, 64자리 규격 위반, 같은 순번에서 다른 지문 | 각각 23503, 23514, 23505 거부 |
| 새 순번, 본문과 다른 규격상 유효한 지문 | 허용 후 rollback. 스크립트에서 LIMIT로 별도 표시 |
| B가 A의 이력 조회·쓰기, 익명 쓰기 | 조회 0행, 쓰기 42501 거부 |
| A의 비공개 영양 링크 및 반복 | 비공개, 동일 링크 ID |
| 원문 줄 키 불일치, B 또는 익명의 링크 쓰기 | 22023 또는 42501 거부 |

## 관제탑 결정 요청

Astra는 해시 대상 바이트와 정규화 규칙, 판정 주체, 기존 자료 재검증 시 불일치 처리 절차를 정한다. 비교 대상은 원문·정규화된 JSON·DB 재직렬화 결과 중 하나로 고정해야 한다. 클라이언트의 번들 해시 검증은 직접 DB에 접근하는 경로까지 보장하지 않는다. 승인 후에는 정상 원문, 키 순서·숫자·유니코드 차이, 내용 한 글자 변경과 새 순번 위조 지문을 함께 검증한다. 현재 운영 자료를 덮어쓰거나 기존 마이그레이션을 수정하지 않는다.
