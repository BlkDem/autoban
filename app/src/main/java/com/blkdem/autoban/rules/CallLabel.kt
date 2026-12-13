package com.blkdem.autoban.rules

/**
 * Подпись звонка от оператора — маркировка по 41-ФЗ: «Организация: категория».
 * Билайн пишет её кириллицей («Ростелеком: связь»), МТС — латиницей («PAO MTS: svyaz i internet»).
 * Чистый Kotlin — покрыт тестами.
 */
object CallLabel {

    data class Marking(val organization: String, val category: String)

    /** «Ростелеком: связь» → (Ростелеком, связь). Без двоеточия или с пустой частью — null. */
    fun parse(label: String?): Marking? {
        val t = label?.trim() ?: return null
        if ("//" in t) return null // content://…, https://…
        val i = t.indexOf(':')
        if (i <= 0 || i == t.lastIndex) return null
        val org = t.substring(0, i).trim()
        val cat = t.substring(i + 1).trim()
        if (letters(org) < 2 || letters(cat) < 2) return null // отсекает время «0:05» и т.п.
        if (org.lowercase().startsWith("sim")) return null
        return Marking(org, cat)
    }

    private val UNMARKED = listOf("без маркировки", "bez markirovki")

    /** Оператор подписал звонок компании без договора маркировки. */
    fun isUnmarked(label: String?): Boolean =
        label != null && Mask.fold(label).let { l -> UNMARKED.any { it in l } }

    /** Подпись оператора: маркировка или «звонок без маркировки». */
    fun isOperatorLabel(text: String?): Boolean = parse(text) != null || isUnmarked(text)

    /**
     * Имя звонящего от сети (CNAP): маркировка «Организация: категория» или просто название —
     * Билайн присылает и такое («ПАО БАНК УРАЛСИБ», «Агент Ростелеком ИТ Линк Солюшнс»).
     * Номер вместо имени (вьетнамские сети шлют номер в поле имени) — не имя.
     */
    fun isName(text: String?): Boolean {
        val t = text?.trim() ?: return false
        return letters(t) >= 2 && "//" !in t
    }

    /**
     * Маска для правила «Маркировка оператора» по подписи звонка: по организации, если есть категория
     * («Ростелеком: связь» → `*Ростелеком*`), иначе по всему названию (`*ПАО БАНК УРАЛСИБ*`).
     * null — подписи нет (номер, «Звонок без маркировки»).
     */
    fun maskFor(label: String?): String? {
        if (!isName(label) || isUnmarked(label)) return null
        return "*" + (parse(label)?.organization ?: label!!.trim()) + "*"
    }

    /** Строки уведомления о звонке, которые не имя звонящего. */
    private val NOT_NAMES = listOf("вызов", "звонок", "звонит", "call", "телефон", "phone", "неизвестн", "unknown", "скрыт", "private")

    /**
     * Заголовок уведомления о входящем: звонилка пишет туда имя звонящего (у Honor — имя от сети).
     * null — там номер или служебная строка («Входящий вызов»).
     */
    fun nameFromTitle(title: String?): String? {
        val t = title?.trim()?.takeIf(::isName) ?: return null
        val folded = Mask.fold(t)
        return t.takeIf { NOT_NAMES.none { it in folded } }
    }

    /**
     * Найти подпись оператора среди текстов уведомления звонилки о входящем.
     * Берём только то, что похоже на маркировку: прочие строки (номер, «Входящий вызов», регион) пропускаем.
     */
    fun fromTexts(texts: List<String?>): String? {
        val list = texts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.distinct()
        return list.firstOrNull { parse(it) != null && !looksLikeNumber(it) } ?: list.firstOrNull { isUnmarked(it) }
    }

    fun looksLikeNumber(s: String): Boolean = s.count { it.isDigit() } >= 5 && letters(s) == 0

    private fun letters(s: String) = s.count { it.isLetter() }
}
