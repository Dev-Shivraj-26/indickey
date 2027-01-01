package com.example.indickeyboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EmojiPanel(st: KbState, a: KbActions, c: KbColors) {
    var cat by remember { mutableIntStateOf(0) }
    val cats = PanelData.emojiCats
    val list = if (cat == -1) st.recents else cats[cat].second
    Column {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🕒", Modifier.weight(1f).clickable { cat = -1 }.padding(6.dp), textAlign = TextAlign.Center, fontSize = 20.sp)
            cats.forEachIndexed { i, (icon, _) ->
                Text(icon, Modifier.weight(1f).clickable { cat = i }.padding(6.dp), textAlign = TextAlign.Center, fontSize = 20.sp)
            }
            Text("⌫", Modifier.weight(1f).clickable { a.onBackspace() }.padding(6.dp), textAlign = TextAlign.Center, fontSize = 20.sp, color = c.text)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(44.dp),
            modifier = Modifier.fillMaxWidth().height((st.keyHeight * 3).dp),
        ) {
            items(list) { e ->
                Text(
                    e, Modifier.clickable { a.onEmoji(e) }.padding(6.dp),
                    fontSize = 25.sp, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun VedicPanel(st: KbState, a: KbActions, c: KbColors) {
    Column {
        Text(
            "वैदिक चिह्न: पहले अक्षर लिखें, फिर चिह्न दबाएँ",
            color = c.hint, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(48.dp),
            modifier = Modifier.fillMaxWidth().height((st.keyHeight * 3).dp),
        ) {
            items(PanelData.vedic) { m ->
                Text(
                    m.label, Modifier.clickable { a.onText(m.ch) }.padding(8.dp),
                    fontSize = 24.sp, color = c.text, textAlign = TextAlign.Center,
                )
            }
        }
    }
}
