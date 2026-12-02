package com.blkdem.autoban.translate

import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.net.HttpURLConnection
import java.net.URL

/**
 * Перевод текста через TLM API (api.tlm.umolab.ru): язык определяется сам, перевод — на русский.
 * Ошибки сети и таймаут → null: SMS уходит без перевода.
 */
class Translator(private val baseUrl: String = DEFAULT_URL, private val apiKey: String? = null) {

    data class Result(
        /** Код исходного языка (ISO 639-1), например `vi`. */
        val source: String?,
        val text: String,
        val translated: Boolean,
    )

    fun translate(text: String, hints: List<String> = emptyList(), target: String = "ru"): Result? {
        val body = buildJsonObject {
            put("text", text)
            put("target", target)
            putJsonArray("hints") { hints.distinct().forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }
        }.toString()
        val c = URL("${baseUrl.trimEnd('/')}/v1/translate").openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 5_000
            c.readTimeout = TIMEOUT_MS
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Accept-Language", "ru")
            apiKey?.takeIf { it.isNotBlank() }?.let { c.setRequestProperty("X-API-Key", it) }
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val json = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            if (code !in 200..299) {
                Log.w(TAG, "translate HTTP $code: ${json.take(200)}")
                null
            } else {
                parse(json)
            }
        } catch (e: Exception) {
            Log.w(TAG, "translate failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val TAG = "Autoban"
        const val DEFAULT_URL = "https://api.tlm.umolab.ru"
        /** Длинная SMS переводится на сервере за 3–4 с; запас — на сеть и очередь. SMS уходит в фоне, ждать не страшно. */
        const val TIMEOUT_MS = 25_000

        private val json = Json { ignoreUnknownKeys = true }

        /** Ответ API → первый результат. Чистый Kotlin — покрыт тестами. */
        fun parse(body: String): Result? = runCatching {
            val first = (json.parseToJsonElement(body).jsonObject["results"] as? JsonArray)?.firstOrNull()?.jsonObject
                ?: return null
            Result(
                source = first["source"]?.jsonPrimitive?.contentOrNull,
                text = first["text"]?.jsonPrimitive?.contentOrNull ?: return null,
                translated = first["translated"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
        }.getOrNull()

        /** Страна SIM (ISO 3166, как в SubscriptionInfo.countryIso) → вероятный язык SMS. */
        fun languageOfCountry(country: String?): String? = COUNTRY_LANG[country?.lowercase()]

        private val COUNTRY_LANG = mapOf(
            "vn" to "vi", "ru" to "ru", "by" to "ru", "kz" to "kk", "ua" to "uk", "th" to "th", "cn" to "zh",
            "tw" to "zh", "hk" to "zh", "jp" to "ja", "kr" to "ko", "id" to "id", "my" to "ms", "ph" to "tl",
            "kh" to "km", "la" to "lo", "tr" to "tr", "de" to "de", "fr" to "fr", "es" to "es", "it" to "it",
            "pt" to "pt", "br" to "pt", "us" to "en", "gb" to "en", "ae" to "ar", "eg" to "ar", "in" to "hi",
            "ge" to "ka", "am" to "hy", "uz" to "uz", "kg" to "ky", "tj" to "tg", "pl" to "pl", "cz" to "cs",
        )

        /** Название языка для подписи перевода. */
        fun languageName(code: String?): String = NAMES[code] ?: (code ?: "?")

        private val NAMES = mapOf(
            "vi" to "вьетнамский", "en" to "английский", "zh" to "китайский", "th" to "тайский", "ko" to "корейский",
            "ja" to "японский", "id" to "индонезийский", "ms" to "малайский", "tl" to "тагальский", "km" to "кхмерский",
            "lo" to "лаосский", "tr" to "турецкий", "de" to "немецкий", "fr" to "французский", "es" to "испанский",
            "it" to "итальянский", "pt" to "португальский", "ar" to "арабский", "hi" to "хинди", "uk" to "украинский",
            "kk" to "казахский", "ka" to "грузинский", "hy" to "армянский", "uz" to "узбекский", "ky" to "киргизский",
            "tg" to "таджикский", "pl" to "польский", "cs" to "чешский", "be" to "белорусский",
        )
    }
}
