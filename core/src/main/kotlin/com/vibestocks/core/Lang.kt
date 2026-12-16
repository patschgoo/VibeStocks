package com.vibestocks.core

import java.util.Locale

/**
 * The app's language. Texts are written in English in the code; on a phone (or app) set to German
 * they are looked up in [German]. A text without a German entry stays English, so a new feature
 * never shows a blank. Dates and numbers follow the same language: English style (1,234.5, Dec)
 * with English texts, German style (1.234,5, Dez.) with German ones.
 */
object Lang {
    /** Read once from the phone's language (Android sets it before any app code runs). Tests can override. */
    @Volatile var german: Boolean = Locale.getDefault().language == "de"

    /** Locale for numbers and dates, matching the texts. */
    val locale: Locale get() = if (german) Locale.GERMANY else Locale.US
}

/** [en] in the app's language. */
fun tx(en: String): String = if (Lang.german) German.map[en] ?: en else en

/** [en] with {0}, {1}… filled in from [args], in the app's language. */
fun txf(en: String, vararg args: Any?): String {
    var s = tx(en)
    args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
    return s
}
