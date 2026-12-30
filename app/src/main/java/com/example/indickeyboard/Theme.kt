package com.example.indickeyboard

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class KbColors(
    val bg: Color,
    val key: Color,
    val keyPressed: Color,
    val func: Color,
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val hint: Color,
    val popup: Color,
    val ripple: Color,
    val radius: Dp = 10.dp,
)

val LocalKb = staticCompositionLocalOf {
    KbColors(Color.DarkGray, Color.Gray, Color.LightGray, Color.Gray, Color.Blue, Color.White, Color.White, Color.LightGray,
        Color.DarkGray, Color.Blue)
}

val ACCENTS = listOf(0xFF3B6FD8, 0xFFE8730C, 0xFF2E7D32, 0xFF7E57C2, 0xFFD81B60)
val ACCENT_NAMES = listOf("नीला", "केसरिया", "हरा", "बैंगनी", "गुलाबी")

@Composable
fun isDarkTheme(s: Settings): Boolean {
    val sys = isSystemInDarkTheme()
    return when (s.themeMode.value) {
        1 -> false
        2, 3 -> true
        else -> sys
    }
}

fun presetScheme(accent: Color, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val surface = if (dark) Color(0xFF1B1C1F) else Color(0xFFF0F2F8)
    val high = if (dark) Color(0xFF3A3C42) else Color.White
    return base.copy(
        primary = accent,
        onPrimary = Color.White,
        secondaryContainer = lerp(surface, accent, 0.28f),
        onSecondaryContainer = if (dark) Color.White else Color(0xFF1B1B1F),
        surface = surface,
        surfaceContainer = surface,
        surfaceContainerLow = surface,
        surfaceContainerHigh = high,
        surfaceContainerHighest = high,
        onSurface = if (dark) Color(0xFFE6E6EA) else Color(0xFF1B1B1F),
        onSurfaceVariant = if (dark) Color(0xFFB4B6BE) else Color(0xFF5B5E68),
    )
}

/** System theme + Material You when available; otherwise a hand-made palette with the chosen accent. */
@Composable
fun appColorScheme(s: Settings): ColorScheme {
    val ctx = LocalContext.current
    val dark = isDarkTheme(s)
    return if (s.dynamic.value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else presetScheme(Color(ACCENTS[s.accent.value.coerceIn(0, ACCENTS.lastIndex)]), dark)
}

@Composable
fun rememberKbColors(s: Settings): KbColors {
    val sc = appColorScheme(s)
    val amoled = s.themeMode.value == 3
    val key = if (amoled) Color(0xFF1C1C1F) else sc.surfaceContainerHighest
    return KbColors(
        bg = if (amoled) Color.Black else sc.surfaceContainerLow,
        key = key,
        keyPressed = lerp(key, sc.primary, 0.35f),
        func = if (amoled) Color(0xFF111114) else sc.secondaryContainer,
        accent = sc.primary,
        onAccent = sc.onPrimary,
        text = sc.onSurface,
        hint = sc.onSurfaceVariant,
        popup = if (amoled) Color(0xFF2A2A2E) else sc.surfaceContainerHigh,
        ripple = sc.primary,
    )
}
