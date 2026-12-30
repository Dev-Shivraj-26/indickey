package com.example.indickeyboard

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.max

// ───────────────────────── root ─────────────────────────

@Composable
fun KeyboardRoot(c: KeyboardController) {
    val s = c.s
    val colors = rememberKbColors(s)
    CompositionLocalProvider(LocalKb provides colors) {
        RippleLayer(
            enabled = s.ripple.value,
            color = colors.ripple,
            modifier = Modifier.fillMaxWidth().background(colors.bg).navigationBarsPadding(),
        ) {
            val side = s.oneHanded.value
            Row(Modifier.fillMaxWidth()) {
                if (side == 2) OneHandRail(c, "⇥", Modifier.weight(0.16f))
                Column(Modifier.weight(if (side == 0) 1f else 0.84f)) {
                    TopStrip(c)
                    if (c.showEmoji) EmojiPanel(c) else KeyRows(c)
                }
                if (side == 1) OneHandRail(c, "⇤", Modifier.weight(0.16f))
            }
        }
    }
}

@Composable
private fun OneHandRail(c: KeyboardController, glyph: String, modifier: Modifier) {
    val k = LocalKb.current
    Box(modifier.fillMaxHeight().clickable { c.s.oneHanded.value = 0 }, contentAlignment = Alignment.Center) {
        Text(glyph, color = k.hint, fontSize = 22.sp)
    }
}

// ───────────────────── ripple background ─────────────────────

private class Ripple(val center: Offset) {
    var start by mutableLongStateOf(-1L)
}

/** Expanding translucent circles under the keys, started by any touch on the keyboard (does not consume touches). */
@Composable
fun RippleLayer(enabled: Boolean, color: Color, modifier: Modifier, content: @Composable () -> Unit) {
    val ripples = remember { mutableStateListOf<Ripple>() }
    var now by remember { mutableLongStateOf(0L) }
    val durationNs = 650_000_000L
    LaunchedEffect(ripples.size > 0) {
        while (ripples.isNotEmpty()) {
            androidx.compose.runtime.withFrameNanos { t ->
                now = t
                ripples.forEach { if (it.start < 0) it.start = t }
                ripples.removeAll { it.start >= 0 && t - it.start > durationNs }
            }
        }
    }
    Box(
        modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (ripples.size < 6) ripples.add(Ripple(d.position))
                }
            }
            .drawBehind {
                val t = now
                val maxR = size.maxDimension * 0.55f
                for (r in ripples) {
                    if (r.start < 0) continue
                    val p = ((t - r.start).toFloat() / durationNs).coerceIn(0f, 1f)
                    val eased = 1f - (1f - p) * (1f - p)
                    drawCircle(color.copy(alpha = 0.22f * (1f - p)), radius = maxR * eased, center = r.center)
                }
            }
    ) { content() }
}

// ───────────────────── top strip: candidates / toolbar ─────────────────────

@Composable
private fun TopStrip(c: KeyboardController) {
    val k = LocalKb.current
    LaunchedEffect(c.message) {
        if (c.message != null) {
            delay(2200)
            c.message = null
        }
    }
    Box(
        Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val msg = c.message
        when {
            msg != null -> Text(msg, color = k.hint, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            c.composing.isNotEmpty() && c.candidates.isNotEmpty() -> CandidateRow(c)
            else -> ToolbarRow(c)
        }
    }
}

@Composable
private fun CandidateRow(c: KeyboardController) {
    val k = LocalKb.current
    Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        c.candidates.forEachIndexed { i, cand ->
            Box(
                Modifier
                    .fillMaxHeight()
                    .clickable { c.pickCandidate(cand) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    cand,
                    color = if (i == 0) k.text else k.hint,
                    fontSize = if (i == 0) 20.sp else 17.sp,
                    fontWeight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ToolbarRow(c: KeyboardController) {
    val k = LocalKb.current
    val items = Settings.parseOrder(c.s.toolbar.value, Settings.TOOLBAR_IDS).filter { it.second }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .background(k.func, RoundedCornerShape(50))
                .clickable { c.cycleMode() }
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                when (c.effectiveMode) { InputMode.EN -> "EN"; InputMode.HT -> "HT"; InputMode.DEV -> "देव" },
                color = k.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.weight(1f))
        items.forEach { (id, _) ->
            val (glyph, active) = when (id) {
                "emoji" -> "😊" to false
                "mic" -> "🎤" to c.listening
                "theme" -> "◐" to false
                "onehand" -> "⇥" to (c.s.oneHanded.value != 0)
                else -> "⚙" to false
            }
            Box(
                Modifier
                    .size(40.dp)
                    .background(if (active) k.accent else Color.Transparent, RoundedCornerShape(50))
                    .clickable {
                        when (id) {
                            "emoji" -> { c.commitComposing(); c.showEmoji = true }
                            "mic" -> c.toggleVoice()
                            "theme" -> c.cycleTheme()
                            "onehand" -> c.cycleOneHanded()
                            else -> c.openSettings()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Text(glyph, fontSize = 18.sp, color = if (active) k.onAccent else k.text) }
        }
    }
}

// ───────────────────────── key rows ─────────────────────────

@Composable
private fun KeyRows(c: KeyboardController) {
    val rows = Layouts.build(c.effectiveMode, c.page, c.s)
    val rowH = (52f * c.s.heightScale.value).dp
    Column(
        Modifier.fillMaxWidth().padding(start = 3.dp, end = 3.dp, top = 2.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(rowH), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { def -> KeyButton(def, c, Modifier.weight(def.weight).fillMaxHeight()) }
            }
        }
    }
}

private fun isMark(s: String): Boolean {
    if (s.isEmpty()) return false
    val t = Character.getType(s.codePointAt(0))
    return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() ||
        t == Character.ENCLOSING_MARK.toInt()
}

/** Show combining marks (matras, Vedic accents) on a dotted circle so they are visible on a key. */
private fun shown(s: String) = if (isMark(s)) "◌$s" else s

private val LONG_FNS = setOf(Fn.SPACE, Fn.LANG, Fn.PERIOD)

@Composable
private fun KeyButton(def: KeyDef, c: KeyboardController, modifier: Modifier) {
    val k = LocalKb.current
    val view = LocalView.current
    val density = LocalDensity.current
    var pressed by remember { mutableStateOf(false) }
    var dir by remember { mutableStateOf<Dir?>(null) }
    val flickPx = with(density) { 24.dp.toPx() }
    val stepPx = with(density) { 20.dp.toPx() }
    val haptic = { if (c.s.haptics.value) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }

    val accent = def is FnKey && (def.fn == Fn.ENTER || (def.fn == Fn.SHIFT && c.shift > 0) || (def.fn == Fn.MIC && c.listening))
    val bg = when {
        accent -> k.accent
        pressed -> k.keyPressed
        def is FnKey -> k.func
        else -> k.key
    }

    Box(
        modifier
            .background(bg, RoundedCornerShape(k.radius))
            .keyGestures(def, c, flickPx, stepPx, { pressed = it }, { dir = it }, haptic),
        contentAlignment = Alignment.Center,
    ) {
        KeyFace(def, c, dir, accent)
        if (pressed && def is CharKey) {
            val target = dir?.let { def.flick[it] } ?: def.out
            val up = with(density) { 64.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -up),
                properties = PopupProperties(focusable = false, clippingEnabled = false),
            ) {
                Box(
                    Modifier.size(56.dp, 60.dp).background(k.popup, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(shown(if (c.shift > 0 && c.effectiveMode != InputMode.DEV) target.uppercase() else target), color = k.text, fontSize = 28.sp) }
            }
        }
    }
}

@Composable
private fun KeyFace(def: KeyDef, c: KeyboardController, dir: Dir?, accent: Boolean) {
    val k = LocalKb.current
    val fg = if (accent) k.onAccent else k.text
    when (def) {
        is CharKey -> {
            val deva = c.effectiveMode == InputMode.DEV && c.page == Page.MAIN
            val label = if (c.shift > 0 && c.effectiveMode != InputMode.DEV && c.page == Page.MAIN) def.label.uppercase() else def.label
            Text(shown(label), color = fg, fontSize = if (deva) 22.sp else 20.sp, maxLines = 1)
            if (def.flick.isNotEmpty() && deva) {
                Box(Modifier.fillMaxSize().padding(2.dp)) {
                    HintText(def.flick[Dir.UP], Dir.UP, dir, Alignment.TopCenter)
                    HintText(def.flick[Dir.DOWN], Dir.DOWN, dir, Alignment.BottomCenter)
                    HintText(def.flick[Dir.LEFT], Dir.LEFT, dir, Alignment.CenterStart)
                    HintText(def.flick[Dir.RIGHT], Dir.RIGHT, dir, Alignment.CenterEnd)
                }
            } else if (def.long != null) {
                Box(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp), contentAlignment = Alignment.TopEnd) {
                    Text(def.long, color = k.hint, fontSize = 10.sp)
                }
            }
        }
        is FnKey -> {
            val (text, size) = when (def.fn) {
                Fn.SHIFT -> (if (c.shift == 2) "⇪" else "⇧") to 22
                Fn.BACKSPACE -> "⌫" to 22
                Fn.ENTER -> c.enterLabel to 22
                Fn.SPACE -> c.spaceLabel to 13
                Fn.SYMBOLS -> (if (c.page == Page.MAIN) "?123" else if (c.effectiveMode == InputMode.DEV) "कखग" else "ABC") to 15
                Fn.MORE -> (if (c.page == Page.SYMBOLS) "वैदिक" else "?123") to 14
                Fn.LANG -> (when (c.effectiveMode) { InputMode.EN -> "EN"; InputMode.HT -> "HT"; InputMode.DEV -> "देव" }) to 16
                Fn.EMOJI -> "😊" to 20
                Fn.MIC -> "🎤" to 20
                Fn.COMMA -> "," to 20
                Fn.PERIOD -> (if (c.effectiveMode == InputMode.DEV) "।" else ".") to 20
            }
            Text(
                text, color = fg, fontSize = size.sp, maxLines = 1, textAlign = TextAlign.Center,
                fontWeight = if (def.fn == Fn.LANG) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun HintText(text: String?, d: Dir, active: Dir?, align: Alignment) {
    if (text == null) return
    val k = LocalKb.current
    Box(Modifier.fillMaxSize(), contentAlignment = align) {
        Text(shown(text), color = if (active == d) k.accent else k.hint, fontSize = 10.sp, maxLines = 1)
    }
}

/** Tap, long-press, flick (4 directions), backspace auto-repeat, and space-bar cursor swiping. */
private fun Modifier.keyGestures(
    def: KeyDef,
    c: KeyboardController,
    flickPx: Float,
    stepPx: Float,
    onPressed: (Boolean) -> Unit,
    onDir: (Dir?) -> Unit,
    haptic: () -> Unit,
): Modifier = pointerInput(def) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        onPressed(true)
        haptic()
        val origin = down.position
        var dir: Dir? = null
        var fired = false
        var swiped = false
        var lastStepX = origin.x
        val isBack = def is FnKey && def.fn == Fn.BACKSPACE
        val isSpace = def is FnKey && def.fn == Fn.SPACE
        val canLong = when (def) {
            is CharKey -> def.long != null
            is FnKey -> def.fn in LONG_FNS
        }
        var deadline = if (canLong || isBack) System.currentTimeMillis() + 380 else Long.MAX_VALUE
        while (true) {
            val wait = deadline - System.currentTimeMillis()
            val event = if (deadline == Long.MAX_VALUE) awaitPointerEvent()
            else withTimeoutOrNull(max(1L, wait)) { awaitPointerEvent() }
            if (event == null) {
                if (isBack) {
                    c.onRepeat(def)
                    deadline = System.currentTimeMillis() + 45
                } else {
                    c.onLong(def)
                    deadline = Long.MAX_VALUE
                    haptic()
                }
                fired = true
                continue
            }
            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
            if (ch.changedToUp() || !ch.pressed) {
                ch.consume()
                break
            }
            ch.consume()
            val p = ch.position
            if (isSpace && !fired) {
                val dx = p.x - lastStepX
                if (abs(dx) >= stepPx) {
                    swiped = true
                    deadline = Long.MAX_VALUE
                    c.moveCursor(if (dx < 0) -1 else 1)
                    lastStepX = p.x
                }
            } else if (def is CharKey && def.flick.isNotEmpty() && !fired) {
                val dx = p.x - origin.x
                val dy = p.y - origin.y
                val nd = when {
                    max(abs(dx), abs(dy)) < flickPx -> null
                    abs(dx) > abs(dy) -> if (dx < 0) Dir.LEFT else Dir.RIGHT
                    else -> if (dy < 0) Dir.UP else Dir.DOWN
                }
                if (nd != dir) {
                    dir = nd
                    onDir(nd)
                }
            }
        }
        onPressed(false)
        onDir(null)
        if (!fired && !swiped) {
            val d = dir
            if (d != null && def is CharKey) c.onFlick(def, d) else c.onTap(def)
        }
    }
}

// ───────────────────────── emoji ─────────────────────────

@Composable
private fun EmojiPanel(c: KeyboardController) {
    val k = LocalKb.current
    val rowH = (52f * c.s.heightScale.value).dp
    var sel by remember { mutableIntStateOf(0) } // 0 = recents
    val recents = c.s.recentEmoji.value.split(' ').filter { it.isNotEmpty() }
    val list = if (sel == 0) recents else EmojiData.categories[sel - 1].second
    Column(Modifier.fillMaxWidth().height(rowH * 4 + 24.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (list.isEmpty()) {
                Text("हाल के इमोजी यहाँ दिखेंगे", color = k.hint, modifier = Modifier.align(Alignment.Center))
            } else {
                LazyVerticalGrid(columns = GridCells.Adaptive(44.dp), modifier = Modifier.fillMaxSize()) {
                    items(list) { e ->
                        Box(Modifier.height(44.dp).clickable { c.commitEmoji(e) }, contentAlignment = Alignment.Center) {
                            Text(e, fontSize = 26.sp)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(44.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(56.dp).fillMaxHeight().clickable { c.showEmoji = false },
                contentAlignment = Alignment.Center,
            ) { Text("ABC", color = k.text, fontWeight = FontWeight.SemiBold) }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                val tabs = listOf("🕘") + EmojiData.categories.map { it.first }
                tabs.forEachIndexed { i, icon ->
                    Box(
                        Modifier
                            .width(44.dp)
                            .fillMaxHeight()
                            .background(if (sel == i) k.func else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { sel = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(icon, fontSize = 20.sp) }
                }
            }
            Box(
                Modifier.width(56.dp).fillMaxHeight().clickable { c.backspace() },
                contentAlignment = Alignment.Center,
            ) { Text("⌫", color = k.text, fontSize = 22.sp) }
        }
    }
}
