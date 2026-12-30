package com.example.indickeyboard

import android.content.Context

/** कीबोर्ड और सेटिंग दोनों इसी से पढ़ते-लिखते हैं। */
class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("indic_prefs", Context.MODE_PRIVATE)

    /** नीचे की पंक्ति में बटनों का क्रम (ids)। SPACE और ENTER हमेशा रहते हैं। */
    var bottomRow: List<String>
        get() {
            val saved = sp.getString("bottom_row", null)?.split(",")?.filter { it in ALL_FN }
            return if (saved != null && REQUIRED.all { it in saved }) saved else DEFAULT_ROW
        }
        set(v) = sp.edit().putString("bottom_row", v.joinToString(",")).apply()

    var keyHeight: Int
        get() = sp.getInt("key_h", 52)
        set(v) = sp.edit().putInt("key_h", v).apply()

    /** 0 = बंद, 1 = बाएँ, 2 = दाएँ */
    var oneHand: Int
        get() = sp.getInt("one_hand", 0)
        set(v) = sp.edit().putInt("one_hand", v).apply()

    var scheme: Int
        get() = sp.getInt("scheme", 0)
        set(v) = sp.edit().putInt("scheme", v).apply()

    var anusvara: Boolean
        get() = sp.getBoolean("anusvara", true)
        set(v) = sp.edit().putBoolean("anusvara", v).apply()

    var nativeDigits: Boolean
        get() = sp.getBoolean("native_digits", false)
        set(v) = sp.edit().putBoolean("native_digits", v).apply()

    var haptics: Boolean
        get() = sp.getBoolean("haptics", true)
        set(v) = sp.edit().putBoolean("haptics", v).apply()

    var voiceLang: String
        get() = sp.getString("voice_lang", "hi-IN") ?: "hi-IN"
        set(v) = sp.edit().putString("voice_lang", v).apply()

    /** "EN", "HT" या "DEV" */
    var lastMode: String
        get() = sp.getString("last_mode", "HT") ?: "HT"
        set(v) = sp.edit().putString("last_mode", v).apply()

    var recentEmoji: List<String>
        get() = sp.getString("recent_emoji", "")?.split(" ")?.filter { it.isNotEmpty() } ?: emptyList()
        set(v) = sp.edit().putString("recent_emoji", v.joinToString(" ")).apply()

    val engineFlags: Int get() = (if (anusvara) 1 else 0) or (if (nativeDigits) 2 else 0)

    companion object {
        val ALL_FN = listOf("SYM", "EMOJI", "VOICE", "LANG", "DEV", "VEDIC", "COMMA", "SPACE", "PERIOD", "ENTER")
        val DEFAULT_ROW = listOf("SYM", "EMOJI", "VOICE", "LANG", "DEV", "SPACE", "PERIOD", "ENTER")
        val REQUIRED = setOf("SPACE", "ENTER")
        val FN_NAMES = mapOf(
            "SYM" to "?123 प्रतीक", "EMOJI" to "इमोजी", "VOICE" to "वॉयस", "LANG" to "HT • EN",
            "DEV" to "देवनागरी", "VEDIC" to "वैदिक चिह्न", "COMMA" to "अल्पविराम ,",
            "SPACE" to "स्पेस", "PERIOD" to "बिंदु / । ", "ENTER" to "एंटर",
        )
        val VOICE_LANGS = listOf(
            "hi-IN" to "हिन्दी", "en-IN" to "English (India)", "mr-IN" to "मराठी", "bn-IN" to "বাংলা",
            "ta-IN" to "தமிழ்", "te-IN" to "తెలుగు", "kn-IN" to "ಕನ್ನಡ", "ml-IN" to "മലയാളം",
        )
    }
}
