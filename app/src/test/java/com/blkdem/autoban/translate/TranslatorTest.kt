package com.blkdem.autoban.translate

import com.blkdem.autoban.telegram.TelegramFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class TranslatorTest {

    @Test fun parsesApiResponse() {
        val body = """{"target":"ru","results":[{"original_length":57,"detected":{"lang":"vi","confidence":0.95,"method":"rule"},
            "source":"vi","model":"nllb-600m","source_restored":"Đơn hàng của bạn đang được giao",
            "text":"Ваш заказ доставляется","translated":true,"cached":false}],"took_ms":812}"""
        assertEquals(Translator.Result("vi", "Ваш заказ доставляется", true), Translator.parse(body))
        assertEquals(Translator.Result("ru", "Ваш код 1234", false),
            Translator.parse("""{"results":[{"source":"ru","text":"Ваш код 1234","translated":false}]}"""))
        assertNull(Translator.parse("""{"error":{"code":"rate_limited"}}"""))
        assertNull(Translator.parse("not json"))
    }

    @Test fun simCountryHints() {
        assertEquals("vi", Translator.languageOfCountry("vn"))
        assertEquals("vi", Translator.languageOfCountry("VN"))
        assertEquals("ru", Translator.languageOfCountry("ru"))
        assertNull(Translator.languageOfCountry(null))
    }

    @Test fun smsWithTranslation() {
        val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val ts = java.time.ZonedDateTime.of(2026, 11, 29, 15, 47, 0, 0, tz.toZoneId()).toInstant().toEpochMilli()
        val m = TelegramFormat.sms(
            "VIETTELPLUS", null, 2, "Viettel", "[TB] Quý khách có 802 điểm <Viettel++>", ts, tz,
            translation = Translator.Result("vi", "У вас 802 балла <Viettel++>", true),
        )
        assertEquals(
            "✉️ <b>SMS</b> · SIM2 (Viettel)\n<b>VIETTELPLUS</b>\n\n[TB] Quý khách có 802 điểm &lt;Viettel++&gt;\n\n" +
                "🌐 <b>Перевод</b> (вьетнамский → русский):\n<i>У вас 802 балла &lt;Viettel++&gt;</i>\n\n29.11.2026 15:47",
            m,
        )
        // Русская SMS (не переводилась) — без блока перевода.
        val ru = TelegramFormat.sms("900", null, 1, null, "Ваш код 1234", ts, tz, Translator.Result("ru", "Ваш код 1234", false))
        assertFalse(ru.contains("Перевод"))
        assertTrue(ru.endsWith("29.11.2026 15:47"))
    }
}
