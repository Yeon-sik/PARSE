package com.pricetrace.receiptscanner.information

/** Only these fixed codes and hints may cross the delivery boundary. */
enum class InformationDeliveryStage { ACCOUNT, SUBMIT, VERIFY, JOURNAL, CARE }

enum class InformationDeliveryIssue(val hint: String) {
    ACCOUNT_CHANGED("계정 또는 서버가 변경됐습니다. 수신 계정을 다시 확인하세요."),
    SIGN_IN("로그인 상태와 수신 계정의 권한을 확인하세요."),
    CORRECT_RECORD("입력 형식이 거절됐습니다. 원문과 지원 형식을 확인하세요."),
    CONFLICT("같은 ID의 다른 내용이 수신함에 있습니다. 정정 기록을 새 ID로 만드세요."),
    RATE_LIMIT("요청이 너무 많습니다. 잠시 후 다시 확인하세요."),
    SERVER("서버가 요청을 처리하지 못했습니다. 잠시 후 수신 여부를 다시 확인하세요."),
    TIMEOUT("응답 시간이 초과됐습니다. 같은 기록의 수신 여부를 다시 확인하세요."),
    NETWORK("연결 상태를 확인하고 같은 기록의 수신 여부를 다시 확인하세요."),
    INVALID_RESPONSE("서버 응답을 확인할 수 없습니다. 수신 여부를 다시 확인하세요."),
    LOCAL_STORAGE("전송 이력을 저장하지 못했습니다. 저장 공간과 수신 여부를 확인하세요."),
    CANCELLED("전송 확인이 중단됐습니다. 같은 기록의 수신 여부를 다시 확인하세요."),
}

class InformationDeliveryFailure(
    val stage: InformationDeliveryStage,
    val issue: InformationDeliveryIssue,
) : IllegalStateException(issue.hint)
