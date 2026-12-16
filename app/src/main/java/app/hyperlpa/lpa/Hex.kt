package app.hyperlpa.lpa

private val UpperHexDigits = charArrayOf(
    '0', '1', '2', '3', '4', '5', '6', '7',
    '8', '9', 'A', 'B', 'C', 'D', 'E', 'F',
)

fun ByteArray.toHexString(): String {
    if (isEmpty()) return ""
    val chars = CharArray(size * 2)
    for (i in indices) {
        val value = this[i].toInt() and 0xFF
        chars[i * 2] = UpperHexDigits[value ushr 4]
        chars[i * 2 + 1] = UpperHexDigits[value and 0x0F]
    }
    return String(chars)
}

fun String.hexToByteArray(): ByteArray {
    var count = 0
    for (i in indices) {
        if (!this[i].isWhitespace()) count++
    }
    require(count % 2 == 0) { "Hex value must contain an even number of characters" }
    val out = ByteArray(count / 2)
    var outIndex = 0
    var high = -1
    for (i in indices) {
        val ch = this[i]
        if (ch.isWhitespace()) continue
        val nibble = when (ch) {
            in '0'..'9' -> ch - '0'
            in 'a'..'f' -> ch - 'a' + 10
            in 'A'..'F' -> ch - 'A' + 10
            else -> throw NumberFormatException("Invalid hex character '$ch'")
        }
        if (high < 0) {
            high = nibble
        } else {
            out[outIndex++] = ((high shl 4) or nibble).toByte()
            high = -1
        }
    }
    return out
}
