package com.blkdem.autoban.telegram

import com.blkdem.autoban.rules.Mask
import com.blkdem.autoban.rules.PhoneNumbers

/** Команды бота и кнопки под сообщениями. Чистый Kotlin — покрыт тестами. */
sealed interface BotCommand {
    data object Help : BotCommand
    data object Stats : BotCommand
    data class Last(val count: Int) : BotCommand
    data class Ban(val pattern: String) : BotCommand
    data class Unban(val pattern: String) : BotCommand
    data class White(val pattern: String) : BotCommand
    /** Пробить номер: отзывы, оператор, регион. */
    data class Who(val number: String) : BotCommand
    /** Сбросить звонящий сейчас звонок (кнопка под сообщением о входящем). null — скрытый номер. */
    data class Hang(val number: String?) : BotCommand
    /** Бан по маркировке звонка из журнала (кнопка): правило по подписи + номер в бан. */
    data class BanLabel(val eventId: Long) : BotCommand
    /** `/banmark *уралсиб*` — правило «Маркировка оператора» по маске: сброс и бан. */
    data class BanMask(val mask: String) : BotCommand
    /** Отменить правило, созданное кнопкой «Бан по маркировке». */
    data class DropRule(val ruleId: Long) : BotCommand
    data class Unknown(val text: String) : BotCommand

    companion object {
        /** `/ban 8 912 345-67-89`, `/last 5`, `/stats@maxautobanbot`. */
        fun parse(text: String): BotCommand? {
            val t = text.trim()
            if (!t.startsWith("/")) return null
            val name = t.substringBefore(' ').substringBefore('@').lowercase()
            val arg = t.substringAfter(' ', "").trim()
            return when (name) {
                "/start", "/help" -> Help
                "/stats" -> Stats
                "/last" -> Last(arg.toIntOrNull()?.coerceIn(1, 50) ?: 10)
                "/ban" -> pattern(arg)?.let(::Ban) ?: Unknown(t)
                "/unban" -> pattern(arg)?.let(::Unban) ?: Unknown(t)
                "/white" -> pattern(arg)?.let(::White) ?: Unknown(t)
                "/banmark" -> markMask(arg)?.let(::BanMask) ?: Unknown(t)
                "/who" -> PhoneNumbers.normalize(arg)?.takeIf { it.startsWith("+") }?.let(::Who) ?: Unknown(t)
                else -> Unknown(t)
            }
        }

        /** `уралсиб` → `*уралсиб*`; маску со `*`, `?` или `re:` оставляем как есть. */
        fun markMask(arg: String): String? {
            val a = arg.trim().takeIf { it.isNotEmpty() } ?: return null
            return if ('*' in a || '?' in a || a.startsWith("re:")) a else "*$a*"
        }

        /** Номер или маска в едином виде списков (см. [com.blkdem.autoban.rules.ListImport.canonical]). */
        fun pattern(arg: String): String? = com.blkdem.autoban.rules.ListImport.canonical(arg)

        /** callback_data кнопок: `ban:+79…`, `unban:+79…`, `white:+79…` (≤ 64 байт). */
        fun fromCallback(data: String): BotCommand? {
            val (op, num) = data.split(':', limit = 2).takeIf { it.size == 2 } ?: return null
            if (op == "hang") return Hang(PhoneNumbers.normalize(num.takeIf { it != "-" }))
            if (op == "bmark") return num.toLongOrNull()?.let(::BanLabel)
            if (op == "unrule") return num.toLongOrNull()?.let(::DropRule)
            val n = PhoneNumbers.normalize(num) ?: return null
            return when (op) {
                "ban" -> Ban(n)
                "unban" -> Unban(n)
                "white" -> White(n)
                "who" -> Who(n)
                else -> null
            }
        }

        const val HELP = "Команды:\n" +
            "/stats — сводка за сегодня и 7 дней\n" +
            "/last 10 — последние звонки\n" +
            "/ban &lt;номер или маска&gt; — в бан-лист\n" +
            "/unban &lt;номер&gt; — убрать из бан-листа\n" +
            "/white &lt;номер&gt; — в белый список\n" +
            "/who &lt;номер&gt; — пробить номер по отзывам\n" +
            "/banmark &lt;маска&gt; — сбрасывать и банить звонки с такой подписью оператора: <code>/banmark уралсиб</code>\n\n" +
            "Кнопки под сообщениями о звонках делают то же самое."
    }
}
