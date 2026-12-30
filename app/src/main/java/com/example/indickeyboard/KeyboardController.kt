package com.example.indickeyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Tap the same Devanagari key twice quickly to get the next form. */
private val DOUBLE_TAP = mapOf(
    "अ" to "आ", "इ" to "ई", "उ" to "ऊ", "ए" to "ऐ", "ओ" to "औ", "ऋ" to "ॠ", "अं" to "अः",
    "क" to "ख", "ग" to "घ", "च" to "छ", "ज" to "झ", "ट" to "ठ", "ड" to "ढ", "त" to "थ", "द" to "ध",
    "प" to "फ", "ब" to "भ", "स" to "श", "श" to "ष", "ल" to "ळ", "न" to "ण",
    "क्" to "ख्", "ग्" to "घ्", "च्" to "छ्", "ज्" to "झ्", "ट्" to "ठ्", "ड्" to "ढ्", "त्" to "थ्",
    "द्" to "ध्", "प्" to "फ्", "ब्" to "भ्", "स्" to "श्", "श्" to "ष्", "ल्" to "ळ्", "न्" to "ण्",
)

/**
 * Keyboard state + all typing logic. The Compose UI only reads state and calls the on* functions.
 * In HT mode, Roman letters are collected in [composing], transliterated by the Rust engine and shown
 * to the app as composing text, so deleting/choosing a candidate re-runs the engine on the Roman source.
 */
class KeyboardController(private val svc: InputMethodService, val s: Settings) {
    var mode by mutableStateOf(InputMode.entries.getOrElse(s.lastMode.value) { InputMode.HT })
        private set
    var page by mutableStateOf(Page.MAIN)
        private set
    var showEmoji by mutableStateOf(false)
    var shift by mutableIntStateOf(0) // 0 off, 1 once, 2 caps lock
        private set
    var composing by mutableStateOf("")
        private set
    var candidates by mutableStateOf<List<String>>(emptyList())
        private set
    var listening by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var enterLabel by mutableStateOf("⏎")
        private set
    var plain by mutableStateOf(false) // password / URL / e-mail fields: no transliteration
        private set

    private var lastShiftTap = 0L
    private var lastTapOut = ""
    private var lastTapAt = 0L
    private var lastTapLen = 0

    private val voice = VoiceInput(
        svc,
        onResult = { text, final ->
            svc.currentInputConnection?.let { ic ->
                ic.setComposingText(text, 1)
                if (final) {
                    ic.finishComposingText()
                    ic.commitText(" ", 1)
                }
            }
        },
        onState = { listening = it },
        onMessage = { message = it },
    )

    val effectiveMode: InputMode get() = if (plain) InputMode.EN else mode

    val spaceLabel: String
        get() = when (effectiveMode) {
            InputMode.EN -> "English"
            InputMode.HT -> if (s.strict.value) "संस्कृत · ITRANS" else "हिंग्लिश → देवनागरी"
            InputMode.DEV -> "देवनागरी"
        }

    private fun flags() = Engine.flags(s.strict.value, s.devDigits.value)

    private fun digits(t: String): String {
        if (!s.devDigits.value || effectiveMode == InputMode.EN) return t
        val sb = StringBuilder()
        for (ch in t) sb.append(if (ch in '0'..'9') ('०' + (ch - '0')) else ch)
        return sb.toString()
    }

    // ---- lifecycle hooks from the service ----

    fun onStartInputView(info: EditorInfo?) {
        resetComposing()
        shift = 0
        showEmoji = false
        val type = info?.inputType ?: 0
        val cls = type and InputType.TYPE_MASK_CLASS
        val v = type and InputType.TYPE_MASK_VARIATION
        plain = cls == InputType.TYPE_CLASS_TEXT && v in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        )
        page = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE ||
            cls == InputType.TYPE_CLASS_DATETIME
        ) Page.SYMBOLS else Page.MAIN
        enterLabel = when ((info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> "→"
            EditorInfo.IME_ACTION_SEARCH -> "⌕"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "⏎"
        }
    }

    fun onFinishInput() {
        commitComposing()
        s.userDict.value = Engine.exportUserDict()
    }

    fun onSelection(candidatesStart: Int) {
        // The app moved the cursor / cleared our composing region behind our back.
        if (composing.isNotEmpty() && candidatesStart < 0) resetComposing()
    }

    fun destroy() {
        voice.release()
        s.userDict.value = Engine.exportUserDict()
    }

    // ---- key events ----

    fun onTap(k: KeyDef) {
        when (k) {
            is CharKey -> typeKey(k.out)
            is FnKey -> fnTap(k.fn)
        }
    }

    fun onFlick(k: CharKey, d: Dir) {
        k.flick[d]?.let { commitDirect(it) }
    }

    fun onLong(k: KeyDef) {
        when (k) {
            is CharKey -> k.long?.let { if (!tryAccent(it)) commitDirect(it) }
            is FnKey -> when (k.fn) {
                Fn.SPACE -> (svc.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showInputMethodPicker()
                Fn.LANG -> openSettings()
                Fn.PERIOD -> commitDirect(if (effectiveMode == InputMode.DEV) "." else "।")
                else -> {}
            }
        }
    }

    fun onRepeat(k: KeyDef) {
        if (k is FnKey && k.fn == Fn.BACKSPACE) backspace()
    }

    private fun fnTap(f: Fn) {
        when (f) {
            Fn.SHIFT -> {
                val now = System.currentTimeMillis()
                shift = if (shift == 2) 0 else if (now - lastShiftTap < 350 && shift == 1) 2 else if (shift == 1) 0 else 1
                lastShiftTap = now
            }
            Fn.BACKSPACE -> backspace()
            Fn.ENTER -> enter()
            Fn.SPACE -> { commitComposing(); svc.currentInputConnection?.commitText(" ", 1) }
            Fn.SYMBOLS -> { commitComposing(); page = if (page == Page.MAIN) Page.SYMBOLS else Page.MAIN }
            Fn.MORE -> page = if (page == Page.SYMBOLS) Page.VEDIC else Page.SYMBOLS
            Fn.LANG -> cycleMode()
            Fn.EMOJI -> { commitComposing(); showEmoji = true }
            Fn.MIC -> toggleVoice()
            Fn.COMMA -> commitDirect(",")
            Fn.PERIOD -> commitDirect(if (effectiveMode == InputMode.DEV) "।" else ".")
        }
    }

    /** Sanskrit/ITRANS mode: while a word is being composed, ' '' ''' ` ^ _ become Vedic accents (see engine). */
    private fun tryAccent(t: String): Boolean {
        if (effectiveMode != InputMode.HT || !s.translit.value || !s.strict.value || composing.isEmpty()) return false
        if (t.length != 1 || t[0] !in "'`^_") return false
        composing += t
        refreshComposing()
        return true
    }

    private fun typeKey(out: String) {
        if (tryAccent(out)) return
        if (effectiveMode == InputMode.HT && s.translit.value && out.length == 1 &&
            out[0].isLetter() && out[0].code < 128
        ) {
            composing += if (shift > 0) out.uppercase() else out
            if (shift == 1) shift = 0
            refreshComposing()
            return
        }
        val t = if (effectiveMode != InputMode.DEV && shift > 0) out.uppercase() else out
        if (shift == 1) shift = 0
        val now = SystemClock.uptimeMillis()
        val twice = if (s.doubleTap.value && effectiveMode == InputMode.DEV) DOUBLE_TAP[t] else null
        if (twice != null && t == lastTapOut && now - lastTapAt < 450) {
            // second quick tap on the same key: replace what the first tap typed
            svc.currentInputConnection?.deleteSurroundingText(lastTapLen, 0)
            lastTapOut = ""
            commitDirect(twice)
            return
        }
        commitDirect(t)
        lastTapOut = t
        lastTapAt = now
        lastTapLen = digits(t).length
    }

    /** Commit text immediately (finishing any word in progress first). */
    fun commitDirect(t: String) {
        commitComposing()
        svc.currentInputConnection?.commitText(digits(t), 1)
    }

    fun commitEmoji(e: String) {
        commitDirect(e)
        val recents = (listOf(e) + s.recentEmoji.value.split(' ').filter { it.isNotEmpty() && it != e }).take(30)
        s.recentEmoji.value = recents.joinToString(" ")
    }

    fun backspace() {
        val ic = svc.currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            composing = composing.dropLast(1)
            if (composing.isEmpty()) {
                ic.setComposingText("", 1)
                ic.finishComposingText()
                candidates = emptyList()
            } else refreshComposing()
            return
        }
        val sel = ic.getSelectedText(0)
        if (!sel.isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingTextInCodePoints(1, 0)
    }

    private fun enter() {
        commitComposing()
        val ic = svc.currentInputConnection ?: return
        val opts = svc.currentInputEditorInfo?.imeOptions ?: 0
        val action = opts and EditorInfo.IME_MASK_ACTION
        val noAction = (opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED && !noAction) {
            ic.performEditorAction(action)
        } else svc.sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    fun moveCursor(delta: Int) {
        commitComposing()
        svc.sendDownUpKeyEvents(if (delta < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
    }

    // ---- composing / candidates ----

    private fun refreshComposing() {
        val ic = svc.currentInputConnection ?: return
        ic.setComposingText(Engine.transliterate(composing, flags()), 1)
        candidates = Engine.candidates(composing, flags())
    }

    fun commitComposing() {
        if (composing.isEmpty()) return
        svc.currentInputConnection?.finishComposingText()
        resetComposing()
    }

    private fun resetComposing() {
        composing = ""
        candidates = emptyList()
    }

    /** User tapped a suggestion: commit it, remember the choice, add a space. */
    fun pickCandidate(text: String) {
        val ic = svc.currentInputConnection ?: return
        val roman = composing
        if (roman.isNotEmpty() && text != roman && text != Engine.transliterate(roman, flags())) {
            Engine.learn(roman, text)
        }
        ic.setComposingText(text, 1)
        ic.finishComposingText()
        ic.commitText(" ", 1)
        resetComposing()
    }

    // ---- modes, voice, misc ----

    fun cycleMode() {
        commitComposing()
        mode = when (mode) {
            InputMode.EN -> InputMode.HT
            InputMode.HT -> InputMode.DEV
            InputMode.DEV -> InputMode.EN
        }
        s.lastMode.value = mode.ordinal
        page = Page.MAIN
        shift = 0
    }

    private fun voiceTag(): String = if (effectiveMode == InputMode.EN) "en-IN" else s.voiceLang.value

    fun toggleVoice() {
        commitComposing()
        if (listening) voice.stop() else voice.start(voiceTag())
    }

    fun cycleTheme() {
        s.themeMode.value = (s.themeMode.value + 1) % 4
    }

    fun cycleOneHanded() {
        s.oneHanded.value = (s.oneHanded.value + 1) % 3
    }

    fun openSettings() {
        svc.startActivity(Intent(svc, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
