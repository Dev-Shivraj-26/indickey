package com.example.indickeyboard

import android.icu.text.BreakIterator

data class Mark(val ch: String, val combining: Boolean) {
    val label: String get() = if (combining) "\u25CC$ch" else ch
}

object PanelData {
    private fun m(code: String, combining: Boolean = true) = Mark(code, combining)

    /** वैदिक/संस्कृत चिह्न। संयोजक चिह्न (combining) को ◌ पर दिखाया जाता है। */
    val vedic: List<Mark> = listOf(
        m("\u0951"), m("\u0952"), m("\u0953"), m("\u0954"),          // उदात्त, अनुदात्त, ग्रेव/एक्यूट
        m("\u1CD0"), m("\u1CD1"), m("\u1CD2"), m("\u1CDA"), m("\u1CDB"), m("\u1CE1"), // वैदिक स्वर-चिह्न
        m("\u0900"), m("\u0901"), m("\u1CF2", false), m("\u1CF5", false), m("\u1CF6", false),
        m("\uA8F2", false), m("\uA8F3", false), m("\u0971", false),
        m("ॐ", false), m("ऽ", false), m("।", false), m("॥", false), m("॰", false),
        m("\uA8E0"), m("\uA8E1"), m("\uA8E2"), m("\uA8E3"), m("\uA8E4"), m("\uA8E5"), m("\uA8E6"), m("\uA8E7"), m("\uA8E8"), m("\uA8E9"),
        m("\u200C", false), m("\u200D", false),
    )

    private fun split(s: String): List<String> {
        val bi = BreakIterator.getCharacterInstance()
        bi.setText(s)
        val out = ArrayList<String>()
        var start = bi.first()
        var end = bi.next()
        while (end != BreakIterator.DONE) {
            out.add(s.substring(start, end))
            start = end
            end = bi.next()
        }
        return out
    }

    val emojiCats: List<Pair<String, List<String>>> = listOf(
        "😀" to split("😀😃😄😁😆😅😂🤣😊😇🙂🙃😉😌😍🥰😘😗😋😛😜🤪😎🤓🥳😏😒😞😔😟😕😣😢😭😤😠😡🤯😳🥺😱😰🤗🤔🤭🤫😶😐😬🙄😴😷🤒"),
        "👍" to split("👍👎👌🤞🤟🤘🤙👈👉👆👇✋🤚🖐️🖖👋🤝🙏💪🙌👏🤲👊✊🫶🫡"),
        "❤️" to split("❤️🧡💛💚💙💜🖤🤍🤎💔💕💞💓💗💖💘💝💯🔥✨⭐🌟💫🎉🎊🎁"),
        "🐶" to split("🐶🐱🐭🐹🐰🦊🐻🐼🐨🐯🦁🐮🐷🐸🐵🐔🐧🐦🦅🦋🐛🐝🐢🐍🐘🦚🦜🐄🐕🐈🌸🌺🌻🌹🌴🌳🌿🍀"),
        "🍛" to split("🍛🍚🍲🥘🍜🍝🍕🍔🍟🌭🌮🌯🥗🍿🥭🍎🍌🍇🍉🍓🍍🥥🥔🧅🧄🌶️🫓🍬🍫🍩🍪🎂🍰🧁☕🍵🥛🍹🍺"),
        "🕉️" to split("🕉️🪔🛕🙏🚩🔱🌺🪷🕌⛪🕍☸️✡️☯️🪁🏏🥁🎶🎵📿🧘🕯️🏔️🌊🌅🌄"),
    )
}
