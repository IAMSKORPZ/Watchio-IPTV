package com.iamskorpz.watchioiptv.feature.settings

import com.iamskorpz.watchioiptv.ui.SettingsHeading
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconKind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamskorpz.watchioiptv.ui.theme.*

@Composable
fun AppearanceScreen(library: WatchioAppearanceLibrary, onBack: () -> Unit, onSelect: (String) -> Unit) {
    BackHandler(onBack = onBack)
    val active = library.activeTheme()
    Column(Modifier.fillMaxSize().padding(16.dp).testTag("appearance-screen")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GalleryTile("appearance-back", false, onBack) { Text("Back", color = Color.White) }
            SettingsHeading("Themes · ${active.name}", WatchioIconKind.Appearance, Modifier.padding(start = 16.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(200.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("appearance-gallery"),
        ) {
            items(WatchioBuiltInThemes.All + library.themes.filterNot { it.isBuiltIn }, key = { it.id }) { theme ->
                val current = theme.id == active.id
                GalleryTile("appearance-preset-${theme.id}", current, { onSelect(theme.id) }) {
                    val c = theme.colors
                    Row(Modifier.fillMaxWidth().height(36.dp).background(c.appBackground.toComposeColor(), RoundedCornerShape(6.dp))
                        .padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (theme.id == WatchioBuiltInThemes.NewYearsEve.id) {
                            Box(Modifier.weight(2f).fillMaxHeight()) { NewYearSky(animate = false) }
                        }
                        listOf(c.primaryPanel, c.secondaryPanel, c.accent, c.focusOutline).forEach {
                            Box(Modifier.weight(1f).fillMaxHeight().background(it.toComposeColor(), RoundedCornerShape(4.dp)))
                        }
                    }
                    Text(theme.name, color = Color.White)
                    Text(if (current) "✓ Selected" else if (theme.isBuiltIn) "Preset" else "Saved theme",
                        color = if (current) Color(0xFF92E7FF) else Color(0xFFCDD5E1), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun GalleryTile(tag: String, current: Boolean, action: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.testTag(tag).heightIn(min = 48.dp)
            .background(if (current) Color(0xFF173451) else Color(0xFF121925), shape)
            .border(if (focused) 3.dp else 1.dp,
                if (focused) Color.White else if (current) Color(0xFF92E7FF) else Color(0xFF566276), shape)
            .onFocusChanged { focused = it.isFocused }
            .semantics { selected = current }
            .clickable(role = Role.Button, onClick = action)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        content = content,
    )
}
