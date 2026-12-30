package com.example.indickeyboard

/** Rust इंजन (libindic_engine.so) का JNI पुल। */
object NativeEngine {
    init { System.loadLibrary("indic_engine") }

    /** scheme: 0 = Hinglish, 1 = ITRANS. flags: bit0 = अनुस्वार, bit1 = देवनागरी अंक */
    @JvmStatic external fun transliterate(input: String, scheme: Int, flags: Int): String

    /** सुझाव "\n" से जुड़े हुए; पहला सबसे अच्छा, आख़िरी मूल रोमन। */
    @JvmStatic external fun candidates(input: String, scheme: Int, flags: Int): String

    @JvmStatic external fun learn(roman: String, chosen: String)
    @JvmStatic external fun loadUserDict(path: String)
    @JvmStatic external fun saveUserDict(path: String)
}
