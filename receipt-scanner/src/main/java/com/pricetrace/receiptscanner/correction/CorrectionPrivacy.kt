package com.pricetrace.receiptscanner.correction

/**
 * Evidence shared across both workflows must not contain payment or personal identifiers.
 * Merchant contact fields are handled separately from product / nutrition evidence.
 */
internal object CorrectionPrivacy {
    private val privateInfo = Regex(
        """카드|승인|거래|현금영수증|(?:주문|영수증)\s*(?:번호|NO)|결제|회원|고객\s*(?:명|번호|ID|아이디)|""" +
            """구매\s*(?:일시|시간)|(?<!\d)(?:[01]?\d|2[0-3]):[0-5]\d(?!\d)|""" +
            """주민|대표자|담당자|성명|수령인|받는\s*분|이메일|E-?MAIL|""" +
            """\b(?:card|approval|transaction|member(?:ship)?|customer|payment|auth\s*code)\b|""" +
            """[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}|\d{6}[- ]\d{7}|""" +
            """(?<!\d)(?:[\d*X]{4}[- *]){2,3}[\d*X]{2,4}(?!\d)|(?<!\d)[\d*]{13,19}(?!\d)""",
        RegexOption.IGNORE_CASE,
    )
    private val merchantContact = Regex(
        """사업자\s*(?:등록)?\s*번호|주소|소재지|전화|연락처|휴대폰|(?<![A-Z])(?:TEL|FAX)(?![A-Z])|""" +
            """(?<!\d)\d{3}[- ]\d{2}[- ]\d{5}(?!\d)|(?<!\d)0\d{1,2}[- )]?\d{3,4}[- ]?\d{4}(?!\d)|""" +
            """(?:특별시|광역시|특별자치시|특별자치도|[가-힣]{2,4}도)\s+[가-힣0-9]+(?:시|군|구)(?:\s+[가-힣0-9]+(?:구|읍|면|동))?\s+[가-힣0-9·.-]+(?:로|길)\s*\d+""",
        RegexOption.IGNORE_CASE,
    )

    fun isPrivate(text: String): Boolean = privateInfo.containsMatchIn(text)

    fun isSensitiveProductText(text: String): Boolean =
        isPrivate(text) || merchantContact.containsMatchIn(text)
}
