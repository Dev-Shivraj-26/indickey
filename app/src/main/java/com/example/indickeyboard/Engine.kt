package com.example.indickeyboard

/** Thin wrapper over the Rust library (libindic_engine.so). Falls back to raw text if the lib is missing. */
object Engine {
    const val FLAG_STRICT = 1
    const val FLAG_DIGITS = 2

    private val loaded: Boolean = try {
        System.loadLibrary("indic_engine")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    val available: Boolean get() = loaded

    fun flags(strict: Boolean, digits: Boolean): Int =
        (if (strict) FLAG_STRICT else 0) or (if (digits) FLAG_DIGITS else 0)

    fun transliterate(input: String, flags: Int): String =
        if (loaded) nTransliterate(input, flags) else input

    fun candidates(input: String, flags: Int): List<String> =
        if (loaded) nCandidates(input, flags).split('\n').filter { it.isNotEmpty() } else listOf(input)

    fun learn(roman: String, chosen: String) {
        if (loaded) nLearn(roman, chosen)
    }

    fun exportUserDict(): String = if (loaded) nExport() else ""

    fun importUserDict(data: String) {
        if (loaded && data.isNotEmpty()) nImport(data)
    }

    @JvmStatic private external fun nTransliterate(input: String, flags: Int): String
    @JvmStatic private external fun nCandidates(input: String, flags: Int): String
    @JvmStatic private external fun nLearn(roman: String, chosen: String)
    @JvmStatic private external fun nExport(): String
    @JvmStatic private external fun nImport(data: String)
}
