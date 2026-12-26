package com.repwise.app.engine

/**
 * Translations. The English text is the key, so English needs no table.
 * Placeholders are {0}, {1}… so word order can change between languages.
 * Tables are generated from the JSON files in shared/i18n by shared/i18n/build.py (same tables as iOS).
 */
object I18n {
    /** "en", "fr" or "es". Set from the phone's language at start-up. */
    @Volatile var lang: String = "en"
        private set

    val supported = listOf("en", "fr", "es")

    fun setLanguage(code: String?) {
        lang = when (code?.lowercase()?.take(2)) {
            "fr" -> "fr"
            "es" -> "es"
            else -> "en"
        }
    }

    /** "reps" for tight places like the number box, where "répétitions" gets cut off. */
    val shortReps: String get() = if (lang == "fr") "rép." else "reps"

    internal fun table(): Map<String, String>? = when (lang) {
        "fr" -> I18nTables.fr
        "es" -> I18nTables.es
        else -> null
    }

    private var reverseLang = ""
    private var reverse: Map<String, String> = emptyMap()

    /** Translated text → its English key (identity if it isn't a translation). Used for exercise names. */
    fun english(text: String): String {
        val t = table() ?: return text
        if (reverseLang != lang) {
            reverse = t.entries.associate { (k, v) -> v to k }
            reverseLang = lang
        }
        return reverse[text] ?: text
    }

    /** Decimal comma for French and Spanish (62,5 kg). */
    val decimalComma: Boolean get() = lang != "en"
}

fun tr(template: String, vararg args: Any?): String {
    var out = I18n.table()?.get(template) ?: template
    args.forEachIndexed { i, a -> out = out.replace("{$i}", a.toString()) }
    return out
}
