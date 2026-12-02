package org.shizuku.nfc

/** Accept whitespace between bytes, but never discard malformed input. */
internal fun decodeNdefHex(hex: String): ByteArray {
    val clean = hex.filterNot { it.isWhitespace() }
    require(clean.isNotEmpty()) { "请输入 NDEF HEX 字符串" }
    require(clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
        "HEX 只能包含 0-9、A-F 和空白字符"
    }
    require(clean.length % 2 == 0) { "HEX 字符串长度必须为偶数" }
    return ByteArray(clean.length / 2) { index ->
        clean.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}
