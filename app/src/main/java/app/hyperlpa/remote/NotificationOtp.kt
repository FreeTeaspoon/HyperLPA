package app.hyperlpa.remote

// Match the sender's language independently of the receiving phone's locale.
// Keep word boundaries off phrases that can be joined to particles or surrounding text.
private val wordKeywords = listOf(
    // English, French, Spanish, Portuguese, Italian and German
    """otp|one[\s-]?time(?:\s+password)?|passcode|pin|(?:verification|security|login|auth(?:entication)?)(?:[\s-]+code)?""",
    """code|c[oó]digo|codice|contrase[ñn]a de un solo uso|senha tempor[aá]ria|mot de passe unique""",
    """(?:best[aä]tigungs|sicherheits|verifizierungs|anmelde|einmal|pr[uü]f|zugangs|login)code|einmalpasswort|m?tan""",
    // Dutch, Polish, Russian, Ukrainian, Turkish, Indonesian, Malay and Vietnamese
    """(?:verificatie|bevestigings|inlog|beveiligings)code|kod|код|одноразовый пароль|kodu(?:nuz)?|[şs]ifre(?:niz)?|kode""",
    """m[ãa] (?:xác thực|xác nhận|xác minh|bảo mật|đăng nhập|xac thuc|xac nhan|xac minh|bao mat|dang nhap)""",
).joinToString("|")

private val phraseKeywords = listOf(
    // Simplified and traditional Chinese, Japanese and Korean
    """(?:验证|校验|动态|认证|确认|安全|登录|短信|驗證|校驗|動態|認證|確認|登入|簡訊)[码碼]|动态密码|動態密碼|一次性密码|一次性密碼""",
    """(?:認証|確認|検証|ログイン|セキュリティ|ワンタイム)(?:コード|番号)|ワンタイムパスワード""",
    """(?:인증|확인|보안|로그인|일회용)\s*(?:번호|코드|비밀번호)""",
    // Arabic, Persian, Hebrew, Hindi, Bengali and Thai
    """رمز (?:التحقق|التأكيد|الدخول|الأمان|التفعيل|المصادقة)|كود التحقق|کد (?:تأیید|تایید|ورود|امنیت)|رمز یکبار مصرف""",
    """קוד (?:אימות|כניסה|חד פעמי)|ओटीपी|कोड|ওটিপি|কোড|รหัส(?:ยืนยัน|ผ่านครั้งเดียว|ตรวจสอบ)""",
).joinToString("|")

private val otpKeyword = """(?<![\p{L}\p{M}])(?:$wordKeywords)(?![\p{L}\p{M}])|$phraseKeywords"""

// Don't pick part of an identifier, a longer number or a phone number split into groups.
private const val Separator = """[ \u00a0\u202f\u2011-]"""
private const val OtpDigits =
    """(?<![\p{Nd}a-zA-Z])(?<!\p{Nd}$Separator)""" +
        """(?:\p{Nd}{3}$Separator\p{Nd}{3}|\p{Nd}{4,8})""" +
        """(?![\p{Nd}a-zA-Z])(?!$Separator\p{Nd})"""
private const val Gap = """[^\p{Nd}.!?。！？]{0,24}"""
private val afterKeyword = Regex("""(?:$otpKeyword)($Gap)($OtpDigits)""", RegexOption.IGNORE_CASE)
private val beforeKeyword = Regex("""($OtpDigits)($Gap)(?:$otpKeyword)""", RegexOption.IGNORE_CASE)

/** Keep the original UTF-16 range for highlighting, even for grouped or non-ASCII digits. */
internal fun detectOtp(text: String): IntRange? {
    if (text.length < 4 || text.none(Char::isDigit)) return null
    // A reference number may precede the keyword. Prefer the closer number, then the one after it.
    val after = afterKeyword.findAll(text).minByOrNull { it.groupValues[1].length }
    val before = beforeKeyword.findAll(text).minByOrNull { it.groupValues[2].length }
    return if (before != null && (after == null || before.groupValues[2].length < after.groupValues[1].length)) {
        before.groups[1]!!.range
    } else after?.groups?.get(2)?.range
}

/** Sign-in fields commonly accept only ASCII digits. Keep leading zeroes. */
internal fun otpDigits(value: String): String = buildString {
    value.codePoints().forEach { point ->
        val digit = Character.digit(point, 10)
        if (digit >= 0) append(digit)
    }
}
