# PARSE-11 영수증·영양 라벨 합성 회귀 기준

`OcrEvaluationBaselineTest`는 합성한 OCR 줄을 기존 파서에 넣고 정답 필드와 비교한다. 이미지 인식기와 Gemini는 호출하지 않는다. 실제 영수증 정확도나 사용자의 검수 시간은 이 결과로 추정할 수 없다.

## 재현

```powershell
.\gradlew.bat :receipt-scanner:testDebugUnitTest --tests '*OcrEvaluationBaselineTest'
```

`receipt-scanner/build/test-results/testDebugUnitTest/TEST-com.pricetrace.receiptscanner.OcrEvaluationBaselineTest.xml`의 `SYNTHETIC` 행을 비교한다.

- 영수증 3개는 합성 마트 영수증에서 분 단위 시각을 달리한다. 판매처·발행일·세액·최종 결제 금액을 검사한다. 변경본에서 날짜 한 자리를 바꾸거나 세액 한 줄을 지운다.
- 라벨 3개는 단백질 양이 다르다. 기준량·열량·나트륨·단백질을 검사한다. 변경본에서 열량 한 자리를 바꾸거나 나트륨 한 줄을 지운다.
- 각 정답에 대해 ① 대체 ② 누락 ③ 두 오류를 함께 주입한다. 두 조건에서 정답과 파서 버전을 고정한다. 정답 6개와 그 변형 6개이며 서로 독립된 실물 표본이 아니다.

## 기대값

| 파서와 입력 | 문서 | 필드 | 오독 | 누락 | CER | 필요한 수정 | 모의 시간 중앙값 |
|---|---:|---:|---:|---:|---:|---:|---:|
| generic-parser.v15 기준 | 3 | 12 | 0 | 0 | 0/411 | 0 | 5초 |
| generic-parser.v15 오류 주입 | 3 | 12 | 2 | 2 | 20/411 (4.87%) | 4 | 8초 |
| nutrition-label-parser.v2 기준 | 3 | 12 | 0 | 0 | 0/267 | 0 | 5초 |
| nutrition-label-parser.v2 오류 주입 | 3 | 12 | 2 | 2 | 30/267 (11.24%) | 4 | 8초 |

CER은 문서별 `ReceiptEvaluationCalculator.levenshteinDistance`의 합을 줄바꿈 포함 정답 문자 수의 합으로 나눈다. 필드값이 틀리면 오독, 비어 있으면 누락으로 한 번만 센다. 수정은 틀리거나 빠진 필드마다 한 번씩 필요하다고 가정했다. 시간은 문서당 5초에 수정마다 3초를 더한 **고정 모의 입력**이다. 실제 검수 이력과 합산하지 않는다.

각 실행에서 영수증의 초안·전사 상태와 품목 신뢰도, 라벨의 파싱 상태와 미확정 시각을 검사한다. 날짜와 열량은 입력 OCR 근거 줄을 가리켜야 한다. 이 테스트에서는 자동 승인이 한 건이라도 있으면 실패한다.

실물 품질 비교에는 동의된 전사 정답과 별도의 검수 시작·종료 시각이 필요하다. 실제 표본이나 원문은 저장소에 넣지 않는다. 모델 제안의 실제 효과는 이번 파서 시험 범위에 포함되지 않는다.
