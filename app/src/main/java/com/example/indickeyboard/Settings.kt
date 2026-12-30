package com.example.indickeyboard

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

class BoolPref(private val sp: SharedPreferences, private val key: String, default: Boolean) {
    private val state = mutableStateOf(sp.getBoolean(key, default))
    var value: Boolean
        get() = state.value
        set(v) { state.value = v; sp.edit().putBoolean(key, v).apply() }
}

class IntPref(private val sp: SharedPreferences, private val key: String, default: Int) {
    private val state = mutableStateOf(sp.getInt(key, default))
    var value: Int
        get() = state.value
        set(v) { state.value = v; sp.edit().putInt(key, v).apply() }
}

class FloatPref(private val sp: SharedPreferences, private val key: String, default: Float) {
    private val state = mutableStateOf(sp.getFloat(key, default))
    var value: Float
        get() = state.value
        set(v) { state.value = v; sp.edit().putFloat(key, v).apply() }
}

class StrPref(private val sp: SharedPreferences, private val key: String, default: String) {
    private val state = mutableStateOf(sp.getString(key, default) ?: default)
    var value: String
        get() = state.value
        set(v) { state.value = v; sp.edit().putString(key, v).apply() }
}

/** All user settings. Backed by SharedPreferences, observable from Compose (same process for IME + settings). */
class Settings private constructor(ctx: Context) {
    private val sp = ctx.getSharedPreferences("indic_keyboard", Context.MODE_PRIVATE)

    // Appearance
    val themeMode = IntPref(sp, "theme_mode", 0)      // 0 system, 1 light, 2 dark, 3 AMOLED black
    val dynamic = BoolPref(sp, "dynamic", true)       // Material You colours (Android 12+)
    val accent = IntPref(sp, "accent", 0)
    val ripple = BoolPref(sp, "ripple", true)         // touch ripple on keyboard background
    val heightScale = FloatPref(sp, "height", 1f)
    val oneHanded = IntPref(sp, "one_handed", 0)      // 0 off, 1 keyboard on left, 2 on right
    val haptics = BoolPref(sp, "haptics", true)

    // Typing
    val translit = BoolPref(sp, "translit", true)     // Roman -> Devanagari in HT mode
    val strict = BoolPref(sp, "strict", false)        // ITRANS-style (Sanskrit / Vedic) instead of Hinglish
    val devDigits = BoolPref(sp, "dev_digits", false)
    val doubleTap = BoolPref(sp, "double_tap", true)  // Devanagari keys: tap twice (अ→आ, क→ख ...)
    val numberRow = BoolPref(sp, "number_row", true)
    val lastMode = IntPref(sp, "last_mode", 1)        // 0 EN, 1 HT, 2 DEV
    val voiceLang = StrPref(sp, "voice_lang", "hi-IN")

    // Button positions (id:enabled, in display order)
    val bottomRow = StrPref(sp, "bottom_row", DEFAULT_BOTTOM)
    val toolbar = StrPref(sp, "toolbar", DEFAULT_TOOLBAR)

    // Data
    val userDict = StrPref(sp, "user_dict", "")
    val recentEmoji = StrPref(sp, "recent_emoji", "")

    companion object {
        const val DEFAULT_BOTTOM = "symbols:1,lang:1,comma:1,emoji:1,space:1,period:1,mic:0,enter:1"
        const val DEFAULT_TOOLBAR = "emoji:1,mic:1,theme:1,onehand:1,settings:1"
        val BOTTOM_IDS = listOf("symbols", "lang", "comma", "emoji", "space", "period", "mic", "enter")
        val TOOLBAR_IDS = listOf("emoji", "mic", "theme", "onehand", "settings")
        val LOCKED = setOf("space", "enter") // cannot be hidden

        @Volatile private var inst: Settings? = null
        fun get(ctx: Context): Settings =
            inst ?: synchronized(this) { inst ?: Settings(ctx.applicationContext).also { inst = it } }

        /** Parses "id:1,id:0" keeping only known ids; missing ids are appended as enabled. */
        fun parseOrder(raw: String, all: List<String>): List<Pair<String, Boolean>> {
            val out = ArrayList<Pair<String, Boolean>>()
            for (part in raw.split(',')) {
                val bits = part.split(':')
                val id = bits[0].trim()
                if (id in all && out.none { it.first == id }) out.add(id to (bits.getOrNull(1) != "0"))
            }
            for (id in all) if (out.none { it.first == id }) out.add(id to true)
            return out
        }

        fun serialize(list: List<Pair<String, Boolean>>): String =
            list.joinToString(",") { "${it.first}:${if (it.second) 1 else 0}" }
    }
}
