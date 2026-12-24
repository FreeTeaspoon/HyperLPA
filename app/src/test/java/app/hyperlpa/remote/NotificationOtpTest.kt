package app.hyperlpa.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationOtpTest {
    private fun code(text: String) = detectOtp(text)?.let(text::substring)

    @Test
    fun findsCodeAfterKeyword() {
        assertEquals("482913", code("Your verification code is 482913. Do not share it."))
        assertEquals("7731", code("OTP: 7731"))
    }

    @Test
    fun findsCodeBeforeKeyword() {
        assertEquals("55120", code("55120 is your login code"))
    }

    @Test
    fun preservesLeadingZeroesAndRequiresProximityOnBothSides() {
        assertEquals("001234", code("Your code: 001234"))
        assertEquals("0007", code("0007 is your PIN"))
        assertNull(code("123456 " + "unrelated message ".repeat(4) + "security notice"))
        assertNull(code("verification notice " + "unrelated message ".repeat(4) + "123456"))
        assertNull(code("PIN 123456789012"))
        assertNull(code("123456789012 is your code"))
        assertEquals("004321", code("Order 123456789012. Your verification code is 004321"))
    }

    @Test
    fun ignoresNumbersWithoutKeyword() {
        assertNull(code("Meet at 1930 near gate 12"))
        assertNull(code("Order 12345678901 has shipped"))
    }

    @Test
    fun ignoresNumbersThatAreTooLongOrShort() {
        assertNull(code("Your code is 123"))
        assertNull(code("Security alert for card 1234567890"))
    }

    @Test
    fun recognizesAppLanguagesWithoutChangingDeviceLocale() {
        for (text in listOf(
            "【银行】您的验证码是004321，5分钟内有效。",
            "004321是您的登入驗證碼，請勿轉發。",
            "您的動態密碼為004321",
            "認証コードは004321です。", "004321 が確認コードです",
            "인증번호는 004321입니다.", "[인증 코드] 004321",
            "Ihr Bestätigungscode lautet 004321.", "Prüfcode: 004321",
            "Tu CÓDIGO de verificación es 004321", "004321 es tu codigo de acceso",
            "Seu código de verificação é 004321.",
            "Votre code de vérification est 004321.",
        )) assertEquals(text, "004321", code(text))
    }

    @Test
    fun recognizesCommonInternationalMessages() {
        for (text in listOf(
            "Il tuo codice di verifica è 004321", "Je verificatiecode is 004321",
            "Twój kod weryfikacyjny: 004321", "Ваш код подтверждения: 004321",
            "004321 — ваш код входу", "Doğrulama kodunuz: 004321",
            "Kode verifikasi Anda: 004321", "Kod keselamatan anda ialah 004321",
            "Mã xác minh của bạn là 004321", "รหัสยืนยันของคุณคือ 004321",
            "קוד אימות: 004321", "رمز التحقق الخاص بك هو 004321",
        )) assertEquals(text, "004321", code(text))
    }

    @Test
    fun preservesOriginalRangeAndCopiesOnlyNormalizedDigits() {
        for ((text, original) in listOf(
            "🔐 验证码：００４３２１，请勿泄露" to "００４３２１",
            "رمز التحقق: ٠٠٤٣٢١" to "٠٠٤٣٢١",
            "کد تایید: ۰۰۴۳۲۱" to "۰۰۴۳۲۱",
            "आपका ओटीपी है ००४३२१" to "००४३२१",
            "আপনার কোড ০০৪৩২১" to "০০৪৩২১",
            "004-321 is your one-time password" to "004-321",
            "Code de sécurité : 004 321" to "004 321",
            "OTP: 004 321" to "004 321",
        )) {
            val match = code(text)
            assertEquals(text, original, match)
            assertEquals(text, "004321", otpDigits(requireNotNull(match)))
        }
    }

    @Test
    fun distinguishesNearbyReferencesFromTheCode() {
        assertEquals("004321", code("尾号1234的银行卡验证码为004321，切勿泄露"))
        assertEquals("004321", code("Order 123456, your verification code is 004321"))
        assertEquals("004321", code("004321 is your code for transaction 123456"))
        assertEquals("004321", code("Reference 123456. Votre code de vérification est 004321."))
    }

    @Test
    fun rejectsPartialNumbersAndUnrelatedMessages() {
        for (text in listOf(
            "您的订单号为123456", "注文番号は123456です", "주문번호 123456",
            "Votre commande 004321 est prête", "Tracking 123456", "Decoded 004321",
            "验证码：１２３４５６７８９", "رمز التحقق: ١٢٣", "PIN ۱۲۳۴۵۶۷۸۹",
            "OTP: 123-456-7890", "Code: 123 456 789", "OTP: AB123456XY",
            "Order 123456. Your code expired", "验证码已过期。订单号123456",
            "验证码" + "请".repeat(25) + "004321",
        )) assertNull(text, code(text))
    }
}
