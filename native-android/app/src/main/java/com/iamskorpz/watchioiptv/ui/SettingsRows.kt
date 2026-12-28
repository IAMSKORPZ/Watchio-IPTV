package com.iamskorpz.watchioiptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamskorpz.watchioiptv.ui.icons.WatchioIcon
import com.iamskorpz.watchioiptv.ui.icons.WatchioIconKind
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors

internal fun settingsInk(surface: Color): Color =
    if (surface.luminance() > 0.179f) Color.Black else Color.White

@Composable
internal fun SettingsHeading(title: String, icon: WatchioIconKind, modifier: Modifier = Modifier,
    ink: Color = LocalWatchioColors.current.textPrimary) {
    Row(modifier.semantics { heading() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WatchioIcon(icon, ink, Modifier.size(20.dp))
        Text(title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SettingsRow(
    title: String,
    icon: WatchioIconKind,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    checked: Boolean? = null,
    chosen: Boolean? = null,
    enabled: Boolean = true,
    expanded: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val surface = (if (focused) colors.surfaceElevated else colors.surfaceCard).copy(alpha = 1f)
    val ink = settingsInk(surface)
    val text = if (enabled) ink else ink.copy(alpha = 0.64f)
    val interaction = when {
        checked != null -> Modifier.toggleable(checked, enabled, Role.Switch) { onClick() }
        chosen != null -> Modifier.selectable(chosen, enabled, Role.RadioButton, onClick = onClick)
        else -> Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(surface)
            .border(if (focused) 3.dp else 1.dp, if (focused) ink else ink.copy(alpha = 0.14f), shape)
            .onFocusChanged { focused = it.isFocused }.then(interaction)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WatchioIcon(icon, text, Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = text, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            subtitle?.let { Text(it, color = ink, fontSize = 14.sp, lineHeight = 19.sp) }
        }
        when {
            checked != null -> Switch(checked, null, enabled = enabled, colors = SwitchDefaults.colors(
                checkedTrackColor = ink, checkedThumbColor = surface,
                uncheckedTrackColor = surface, uncheckedThumbColor = ink, uncheckedBorderColor = ink,
            ))
            chosen != null -> RadioButton(chosen, null, enabled = enabled,
                colors = RadioButtonDefaults.colors(selectedColor = ink, unselectedColor = ink))
            else -> {
                value?.let { Text(it, color = text, fontSize = 14.sp, modifier = Modifier.widthIn(max = 108.dp)) }
                Text(if (expanded) "⌄" else "›", color = text, fontSize = 22.sp)
            }
        }
    }
}

@Composable
internal fun SettingsSurface(content: @Composable () -> Unit) {
    val colors = LocalWatchioColors.current
    val panel = colors.surfaceCard.copy(alpha = 1f)
    val ink = settingsInk(panel)
    val accent = colors.liveTvAccent.copy(alpha = 1f)
    val scheme = (if (ink == Color.White) darkColorScheme() else lightColorScheme()).copy(
        surface = panel, onSurface = ink, onSurfaceVariant = ink, outline = ink.copy(alpha = 0.65f),
        primary = ink, onPrimary = panel, secondary = accent, onSecondary = settingsInk(accent),
        surfaceContainerHigh = panel,
    )
    MaterialTheme(colorScheme = scheme) {
        Surface(Modifier.widthIn(max = 760.dp).fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            color = panel, contentColor = ink, content = content)
    }
}
