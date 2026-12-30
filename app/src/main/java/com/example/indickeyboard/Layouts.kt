package com.example.indickeyboard

enum class Dir { UP, DOWN, LEFT, RIGHT }

enum class Fn { SHIFT, BACKSPACE, ENTER, SPACE, SYMBOLS, MORE, LANG, EMOJI, MIC, COMMA, PERIOD }

enum class InputMode { EN, HT, DEV }

enum class Page { MAIN, SYMBOLS, VEDIC }

sealed interface KeyDef {
    val weight: Float
}

/** A key that outputs text. [flick] maps swipe direction -> output; [long] is the long-press output. */
data class CharKey(
    val label: String,
    val flick: Map<Dir, String> = emptyMap(),
    val long: String? = null,
    override val weight: Float = 1f,
    val out: String = label,
) : KeyDef

data class FnKey(val fn: Fn, override val weight: Float = 1.3f) : KeyDef

object Layouts {
    private val LONG_ROW1 = "1234567890"
    private val LONG_ROW2 = "@#₹_&-+()"
    private val LONG_ROW3 = "*\"':;!?"

    private fun fk(t: String, l: String, u: String, r: String, d: String) =
        CharKey(t, mapOf(Dir.LEFT to l, Dir.UP to u, Dir.RIGHT to r, Dir.DOWN to d))

    private fun qwerty(s: Settings): List<List<KeyDef>> {
        val rows = ArrayList<List<KeyDef>>()
        if (s.numberRow.value) rows.add(LONG_ROW1.map { CharKey(it.toString()) })
        val digitsLong = !s.numberRow.value
        rows.add("qwertyuiop".mapIndexed { i, c ->
            CharKey(c.toString(), long = if (digitsLong) LONG_ROW1[i].toString() else null)
        })
        rows.add("asdfghjkl".mapIndexed { i, c -> CharKey(c.toString(), long = LONG_ROW2[i].toString(), weight = 1f) })
        rows.add(
            listOf<KeyDef>(FnKey(Fn.SHIFT, 1.4f)) +
                "zxcvbnm".mapIndexed { i, c -> CharKey(c.toString(), long = LONG_ROW3[i].toString()) } +
                FnKey(Fn.BACKSPACE, 1.4f)
        )
        return rows
    }

    private fun deva(): List<List<KeyDef>> = listOf(
        listOf(fk("क", "ख", "ग", "घ", "ङ"), fk("च", "छ", "ज", "झ", "ञ"), fk("ट", "ठ", "ड", "ढ", "ण"),
            fk("त", "थ", "द", "ध", "न"), fk("प", "फ", "ब", "भ", "म")),
        listOf(fk("य", "र", "ल", "व", "ळ"), fk("श", "ष", "स", "ह", "क्ष"), fk("ज्ञ", "त्र", "श्र", "ड़", "ढ़"),
            fk("ा", "ि", "ी", "ु", "ू"), fk("े", "ै", "ो", "ौ", "ृ")),
        listOf(fk("अ", "आ", "इ", "ई", "उ"), fk("ऊ", "ऋ", "ए", "ऐ", "ओ"), fk("औ", "अं", "अः", "ँ", "ऽ"),
            fk("्", "़", "।", "॥", "ॐ"), FnKey(Fn.BACKSPACE, 1f)),
    )

    private fun symbols(): List<List<KeyDef>> = listOf(
        "1234567890".map { CharKey(it.toString()) },
        "@#₹%&-+()/".map { CharKey(it.toString()) },
        listOf<KeyDef>(FnKey(Fn.MORE, 1.4f)) + "*\"':;!?".map { CharKey(it.toString()) } + FnKey(Fn.BACKSPACE, 1.4f),
        "=<>[]{}\\|~".map { CharKey(it.toString()) },
    )

    private fun vedic(): List<List<KeyDef>> {
        fun m(vararg cp: Int) = cp.map { CharKey(String(Character.toChars(it))) }
        return listOf(
            m(0x0951, 0x0952, 0x0953, 0x0954, 0x1CDA, 0x1CDB, 0x1CE0),
            m(0x1CD0, 0x1CD1, 0x1CD2, 0x1CD3, 0x1CD4, 0x1CF5, 0x1CF6),
            listOf<KeyDef>(FnKey(Fn.MORE, 1.4f)) + m(0x0950, 0x093D, 0x0964, 0x0965, 0x0970) + FnKey(Fn.BACKSPACE, 1.4f),
        )
    }

    private fun bottom(s: Settings, page: Page): List<KeyDef> {
        val items = Settings.parseOrder(s.bottomRow.value, Settings.BOTTOM_IDS)
        return items.filter { it.second || it.first in Settings.LOCKED }.map { (id, _) ->
            when (id) {
                "symbols" -> FnKey(Fn.SYMBOLS, 1.3f)
                "lang" -> FnKey(Fn.LANG, 1.1f)
                "comma" -> FnKey(Fn.COMMA, 0.8f)
                "emoji" -> FnKey(Fn.EMOJI, 1f)
                "mic" -> FnKey(Fn.MIC, 1f)
                "period" -> FnKey(Fn.PERIOD, 0.8f)
                "enter" -> FnKey(Fn.ENTER, 1.4f)
                else -> FnKey(Fn.SPACE, 4f)
            }
        }
    }

    fun build(mode: InputMode, page: Page, s: Settings): List<List<KeyDef>> {
        val top = when (page) {
            Page.SYMBOLS -> symbols()
            Page.VEDIC -> vedic()
            Page.MAIN -> if (mode == InputMode.DEV) deva() else qwerty(s)
        }
        return top + listOf(bottom(s, page))
    }
}
