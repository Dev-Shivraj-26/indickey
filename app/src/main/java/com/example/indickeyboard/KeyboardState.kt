package com.example.indickeyboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Mode { EN, HT, DEV, SYM, EMOJI, VEDIC }

/** Compose UI इसी को देखता है; Service इसे बदलता है। */
class KbState {
    var mode by mutableStateOf(Mode.HT)
    /** EN या HT: QWERTY कौन-सा रूप है */
    var qwerty by mutableStateOf(Mode.HT)
    /** पैनल (SYM/इमोजी/वैदिक) से वापसी का मोड */
    var returnMode by mutableStateOf(Mode.HT)
    var shift by mutableStateOf(false)
    var lock by mutableStateOf(false)
    var candidates by mutableStateOf<List<String>>(emptyList())
    var listening by mutableStateOf(false)
    var hint by mutableStateOf<String?>(null)
    var bottomRow by mutableStateOf(Prefs.DEFAULT_ROW)
    var keyHeight by mutableStateOf(52)
    var oneHand by mutableStateOf(0)
    var haptics by mutableStateOf(true)
    var recents by mutableStateOf<List<String>>(emptyList())
}

class KbActions(
    val onText: (String) -> Unit,
    val onBackspace: () -> Unit,
    val onEnter: () -> Unit,
    val onSpace: () -> Unit,
    val onShift: () -> Unit,
    val onFn: (String) -> Unit,
    val onCandidate: (String) -> Unit,
    val onEmoji: (String) -> Unit,
)
