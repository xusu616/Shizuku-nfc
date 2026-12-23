package org.shizuku.nfc

/** Validate user input without rewriting the URI payload or decoding its escapes. */
internal fun validateNdefUri(input: String): String {
    val uri = input.trim()
    require(uri.isNotEmpty()) { "请输入 NFC URL / Scheme" }
    require(Regex("^[A-Za-z][A-Za-z0-9+.-]*:.+$").matches(uri)) {
        "请输入包含协议的 URL / Scheme，例如 https://example.com 或 alipay://nfc/app"
    }
    require(uri.none { it.isWhitespace() || it.isISOControl() }) {
        "URL / Scheme 不能包含空白或控制字符，请使用百分号编码"
    }
    return uri
}
