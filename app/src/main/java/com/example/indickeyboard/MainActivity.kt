package com.example.indickeyboard

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val s = Settings.get(this)
        setContent {
            MaterialTheme(colorScheme = appColorScheme(s)) {
                Surface(Modifier.fillMaxSize()) { SettingsScreen(s) }
            }
        }
    }
}

@Composable
private fun SettingsScreen(s: Settings) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("इंडिक कीबोर्ड", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (!Engine.available) {
            Text("⚠ Rust इंजन (libindic_engine.so) नहीं मिला। build_rust.sh चलाकर दोबारा बनाएँ।", color = MaterialTheme.colorScheme.error)
        }

        Section("शुरू करें") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { ctx.startActivity(Intent(AndroidSettings.ACTION_INPUT_METHOD_SETTINGS)) }) { Text("चालू करें") }
                OutlinedButton(onClick = {
                    (ctx.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
                }) { Text("चुनें") }
            }
            var test by remember { mutableStateOf("") }
            OutlinedTextField(
                value = test, onValueChange = { test = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("यहाँ टाइप करके देखें (HT मोड में: kaise ho)") },
            )
        }

        Section("रंग और थीम") {
            ChipRow(listOf("सिस्टम", "लाइट", "डार्क", "AMOLED"), s.themeMode.value) { s.themeMode.value = it }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow("Material You (वॉलपेपर के रंग)", s.dynamic.value) { s.dynamic.value = it }
            }
            if (!s.dynamic.value || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ACCENTS.forEachIndexed { i, c ->
                        Box(
                            Modifier
                                .size(if (s.accent.value == i) 40.dp else 32.dp)
                                .background(Color(c), CircleShape)
                                .clickable { s.accent.value = i }
                        )
                    }
                }
                Text(ACCENT_NAMES[s.accent.value.coerceIn(0, ACCENT_NAMES.lastIndex)], fontSize = 12.sp)
            }
            SwitchRow("टच पर रिपल इफ़ेक्ट (बैकग्राउंड)", s.ripple.value) { s.ripple.value = it }
            Text("कुंजी की ऊँचाई", fontSize = 14.sp)
            Slider(value = s.heightScale.value, onValueChange = { s.heightScale.value = it }, valueRange = 0.8f..1.3f)
            Text("एक हाथ वाला मोड", fontSize = 14.sp)
            ChipRow(listOf("बंद", "बाएँ", "दाएँ"), s.oneHanded.value) { s.oneHanded.value = it }
        }

        Section("टाइपिंग") {
            SwitchRow("रोमन → देवनागरी (HT मोड)", s.translit.value) { s.translit.value = it }
            SwitchRow("संस्कृत / वैदिक (ITRANS) नियम", s.strict.value) { s.strict.value = it }
            SwitchRow("देवनागरी अंक (१२३)", s.devDigits.value) { s.devDigits.value = it }
            SwitchRow("डबल-टैप (अ दो बार = आ, क दो बार = ख)", s.doubleTap.value) { s.doubleTap.value = it }
            SwitchRow("नंबर पंक्ति", s.numberRow.value) { s.numberRow.value = it }
            SwitchRow("कंपन (हैप्टिक)", s.haptics.value) { s.haptics.value = it }
            Text("वॉयस टाइपिंग की भाषा", fontSize = 14.sp)
            val langs = listOf("hi-IN", "mr-IN", "en-IN", "bn-IN", "ta-IN", "te-IN", "kn-IN", "ml-IN", "gu-IN", "pa-IN")
            Row(Modifier.horizontalScrollCompat(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                langs.forEach { l ->
                    FilterChip(selected = s.voiceLang.value == l, onClick = { s.voiceLang.value = l }, label = { Text(l) })
                }
            }
        }

        Section("बटनों की जगह") {
            Text("नीचे की पंक्ति", fontWeight = FontWeight.SemiBold)
            OrderEditor(s.bottomRow.value, Settings.BOTTOM_IDS, BOTTOM_NAMES, Settings.LOCKED) { s.bottomRow.value = it }
            Text("ऊपर की टूलबार", fontWeight = FontWeight.SemiBold)
            OrderEditor(s.toolbar.value, Settings.TOOLBAR_IDS, TOOLBAR_NAMES, emptySet()) { s.toolbar.value = it }
            TextButton(onClick = {
                s.bottomRow.value = Settings.DEFAULT_BOTTOM
                s.toolbar.value = Settings.DEFAULT_TOOLBAR
            }) { Text("डिफ़ॉल्ट पर लौटें") }
        }

        Section("HT मोड में उदाहरण") {
            Text(
                "kaise ho → कैसे हो\nhindi → हिंदी\nghanTa → घंटा (T = ट)\ntamaatar → तमातर, सुझाव में टमाटर\n" +
                    "ITRANS: saMskRRitam → संस्कृतम्, agni^mILe → अग्नि॑मीळे\n" +
                    "स्पेस दबाने पर पहला सुझाव लग जाता है; दूसरा सुझाव चुनने पर कीबोर्ड उसे याद रखता है।",
                fontSize = 14.sp,
            )
        }
        Text("यह ऐप इंटरनेट अनुमति नहीं माँगता। वॉयस टाइपिंग फ़ोन की अपनी स्पीच सेवा से होती है।", fontSize = 12.sp)
    }
}

private val BOTTOM_NAMES = mapOf(
    "symbols" to "?123 / ABC", "lang" to "भाषा (EN/HT/देव)", "comma" to "कॉमा  ,", "emoji" to "इमोजी 😊",
    "space" to "स्पेस", "period" to "पूर्णविराम  . / ।", "mic" to "माइक 🎤", "enter" to "एंटर",
)
private val TOOLBAR_NAMES = mapOf(
    "emoji" to "इमोजी", "mic" to "माइक", "theme" to "थीम बदलें", "onehand" to "एक हाथ मोड", "settings" to "सेटिंग",
)

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun ChipRow(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { i, t -> FilterChip(selected = selected == i, onClick = { onSelect(i) }, label = { Text(t) }) }
    }
}

private fun Modifier.horizontalScrollCompat(): Modifier = this

/** Re-order with ▲ ▼ and show/hide with a switch. Stored as "id:1,id:0". */
@Composable
private fun OrderEditor(
    raw: String,
    all: List<String>,
    names: Map<String, String>,
    locked: Set<String>,
    onChange: (String) -> Unit,
) {
    val items = Settings.parseOrder(raw, all)
    fun move(i: Int, d: Int) {
        val j = i + d
        if (j !in items.indices) return
        val m = items.toMutableList()
        val t = m[i]; m[i] = m[j]; m[j] = t
        onChange(Settings.serialize(m))
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { i, (id, on) ->
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(names[id] ?: id, Modifier.weight(1f))
                TextButton(onClick = { move(i, -1) }, enabled = i > 0) { Text("▲") }
                TextButton(onClick = { move(i, 1) }, enabled = i < items.lastIndex) { Text("▼") }
                Switch(
                    checked = on || id in locked, enabled = id !in locked,
                    onCheckedChange = { v -> onChange(Settings.serialize(items.map { if (it.first == id) id to v else it })) },
                )
            }
        }
    }
}
