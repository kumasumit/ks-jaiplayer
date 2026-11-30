package com.ks.jaiplayer.tvweb

/** The language shown: the viewer's choice ("en", "hi"), or else the TV's when it is one of these. */
fun pickLanguage(choice: String?, system: String?): String = when {
    choice == "en" || choice == "hi" -> choice
    system?.lowercase()?.startsWith("hi") == true -> "hi"
    else -> "en"
}

/** The interface text in [language]; a text missing there shows in English. */
class Texts(val language: String) {
    private val own = if (language == "hi") strings_hi else strings_en

    fun get(key: String, vararg values: Pair<String, Any>): String {
        val text = own[key] ?: strings_en[key] ?: key
        return values.fold(text) { t, (name, value) -> t.replace("{$name}", value.toString()) }
    }

    /** A text with a count; Hindi uses its "one" form for 0 as well as 1. */
    fun count(key: String, count: Int): String {
        val one = count == 1 || (language == "hi" && count == 0)
        return get("$key#${if (one) "one" else "other"}", "count" to count)
    }
}
