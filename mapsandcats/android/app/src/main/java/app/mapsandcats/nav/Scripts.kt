package app.mapsandcats.nav

import org.json.JSONArray
import org.json.JSONObject

/** Splits text by writing system so each part is spoken in its own language (a Chinese street name gets a Chinese voice). */
object Scripts {
    private fun langOf(cp: Int): String? = when (Character.UnicodeScript.of(cp)) {
        Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA -> "ja-JP"
        Character.UnicodeScript.HANGUL -> "ko-KR"
        Character.UnicodeScript.HAN -> "zh-CN"
        Character.UnicodeScript.DEVANAGARI -> "hi-IN"
        Character.UnicodeScript.THAI -> "th-TH"
        Character.UnicodeScript.ARABIC -> "ar-SA"
        Character.UnicodeScript.CYRILLIC -> "ru-RU"
        Character.UnicodeScript.HEBREW -> "he-IL"
        Character.UnicodeScript.TAMIL -> "ta-IN"
        Character.UnicodeScript.GREEK -> "el-GR"
        Character.UnicodeScript.BENGALI -> "bn-IN"
        else -> ""   // Latin etc: the phone's own voice
    }

    private fun neutral(cp: Int): Boolean =
        Character.isWhitespace(cp) || Character.isDigit(cp) || when (Character.getType(cp).toByte()) {
            Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
            Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION,
            Character.MATH_SYMBOL, Character.CURRENCY_SYMBOL, Character.MODIFIER_SYMBOL, Character.OTHER_SYMBOL -> true
            else -> false
        }

    /** The JSON the shared Speaker takes: [{"text":"...","lang":"zh-CN"}, ...] */
    fun segments(text: String): String {
        val out = JSONArray()
        var lang = ""; val cur = StringBuilder()
        fun flush() { if (cur.isNotBlank()) out.put(JSONObject().put("text", cur.toString()).put("lang", lang)); cur.setLength(0) }
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i); val n = Character.charCount(cp)
            if (!neutral(cp)) { val l = langOf(cp); if (l != lang) { flush(); lang = l ?: "" } }
            cur.appendCodePoint(cp); i += n
        }
        flush()
        return out.toString()
    }
}
