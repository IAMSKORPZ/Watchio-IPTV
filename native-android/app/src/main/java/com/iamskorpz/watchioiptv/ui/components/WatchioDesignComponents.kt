package com.iamskorpz.watchioiptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioBorders
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioColors
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioComponentSizes
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioPosterTokens
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioRadii
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioSpacing
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioTypography
import com.iamskorpz.watchioiptv.ui.theme.LocalWatchioAppearance
import com.iamskorpz.watchioiptv.ui.theme.BrowseLayer
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.newYearHomeTrim
import com.iamskorpz.watchioiptv.ui.theme.browseFill
import com.iamskorpz.watchioiptv.ui.theme.toComposeColor
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip

enum class WatchioButtonVariant {
    Primary,
    Secondary,
    Ghost,
    Danger,
    CompactAction,
}

enum class WatchioSurfaceRole { Card, Panel, Control }

internal val WatchioFocusVisualActiveKey = SemanticsPropertyKey<Boolean>("WatchioFocusVisualActive")
internal var SemanticsPropertyReceiver.watchioFocusVisualActive by WatchioFocusVisualActiveKey

internal fun semanticOutlineWidthDp(
    role: WatchioSurfaceRole,
    appearance: com.iamskorpz.watchioiptv.ui.theme.WatchioThemeDefinition,
): Float = when (role) {
    WatchioSurfaceRole.Card -> appearance.cards.outlineWidthDp
    WatchioSurfaceRole.Panel -> appearance.surfaces.outlineWidthDp
    WatchioSurfaceRole.Control -> appearance.controls.outlineWidthDp
}

internal fun semanticBorderWidthDp(
    role: WatchioSurfaceRole,
    appearance: com.iamskorpz.watchioiptv.ui.theme.WatchioThemeDefinition,
    focused: Boolean,
    selected: Boolean = false,
    selectedWidthDp: Float? = null,
): Float = when {
    focused -> appearance.focus.outlineWidthDp
    selected && selectedWidthDp != null -> selectedWidthDp
    else -> semanticOutlineWidthDp(role, appearance)
}

@Composable
fun Modifier.watchioSemanticBorder(
    role: WatchioSurfaceRole,
    shape: Shape,
    focused: Boolean = false,
    selected: Boolean = false,
    normalColor: Color? = null,
    selectedColor: Color? = null,
    selectedWidth: Dp? = null,
): Modifier {
    val appearance = LocalWatchioAppearance.current
    val colors = LocalWatchioColors.current
    val width = semanticBorderWidthDp(
        role = role,
        appearance = appearance,
        focused = focused,
        selected = selected,
        selectedWidthDp = selectedWidth?.value,
    ).dp
    if (width <= 0.dp) return this
    val color = when {
        focused -> colors.focusBorder
        selected -> selectedColor ?: colors.selectedCardOutline
        normalColor != null -> normalColor
        role == WatchioSurfaceRole.Panel -> appearance.surfaces.outlineColor.toComposeColor()
        role == WatchioSurfaceRole.Control -> colors.buttonOutline
        else -> colors.cardOutline
    }
    return border(BorderStroke(width, color), shape)
}

@Composable
fun WatchioCard(
    modifier: Modifier = Modifier,
    surfaceRole: WatchioSurfaceRole = WatchioSurfaceRole.Card,
    focusRequester: FocusRequester? = null,
    accent: Color = LocalWatchioColors.current.focusGlow,
    selected: Boolean = false,
    enabled: Boolean = true,
    minWidth: Dp = LocalWatchioComponentSizes.current.cardMinWidth,
    minHeight: Dp = LocalWatchioComponentSizes.current.cardMinHeight,
    contentDescription: String? = null,
    focusedBackgroundAlpha: Float = 0.16f,
    backgroundColor: Color? = null,
    outlineColor: Color? = null,
    selectedBackgroundColor: Color? = null,
    selectedOutlineColor: Color? = null,
    backgroundAlpha: Float? = null,
    browseLayer: BrowseLayer? = null,
    interactionModifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val colors = LocalWatchioColors.current
    val radii = LocalWatchioRadii.current
    val borders = LocalWatchioBorders.current
    val appearance = LocalWatchioAppearance.current
    val interactionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val cornerRadius = when (surfaceRole) {
        WatchioSurfaceRole.Card -> appearance.cards.cornerRadiusDp.dp
        WatchioSurfaceRole.Panel -> appearance.surfaces.cornerRadiusDp.dp
        WatchioSurfaceRole.Control -> appearance.controls.cornerRadiusDp.dp
    }
    val shape = RoundedCornerShape(cornerRadius)
    val active = focused || selected
    val borderWidth = if (focused) borders.focused else semanticOutlineWidthDp(surfaceRole, appearance).dp
    val borderColor = when {
        focused -> colors.focusBorder
        selected -> selectedOutlineColor ?: colors.selectedCardOutline
        outlineColor != null -> outlineColor
        surfaceRole == WatchioSurfaceRole.Panel -> appearance.surfaces.outlineColor.toComposeColor()
        surfaceRole == WatchioSurfaceRole.Control -> colors.buttonOutline
        else -> colors.cardOutline
    }
    val clickableModifier = if (onClick != null && enabled) {
        Modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
            .scale(if (focused) appearance.focus.scale else 1f)
            .shadow(
                elevation = if (focused) (16f * appearance.focus.glowIntensity).dp else 0.dp,
                shape = shape,
                ambientColor = appearance.colors.focusGlow.toComposeColor().copy(alpha = appearance.focus.glowIntensity),
                spotColor = appearance.colors.focusGlow.toComposeColor().copy(alpha = appearance.focus.glowIntensity),
            )
            .semantics { watchioFocusVisualActive = focused }
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .then(if (onClick != null && !enabled) Modifier.semantics { disabled() } else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .then(interactionModifier)
            .then(clickableModifier),
        color = Color.Transparent,
        shape = shape,
    ) {
        val background = when {
            focused -> colors.focusedSurface
            selected -> selectedBackgroundColor ?: colors.selectedCardSurface
            else -> (backgroundColor ?: colors.cardSurface).copy(alpha = backgroundAlpha ?: appearance.cards.opacity)
        }
        val fill = background.browseFill(appearance.id, browseLayer, focused, selected)
        Box(Modifier.background(fill).alpha(if (enabled) 1f else appearance.controls.disabledOpacity)) {
            content(focused)
            if (browseLayer == BrowseLayer.OuterPanel && appearance.id == WatchioBuiltInThemes.NewYearsEve.id) {
                Box(Modifier.matchParentSize().newYearHomeTrim(true, cornerRadius, sparkles = false))
            }
            if (borderWidth > 0.dp) {
                Box(
                    Modifier
                        .matchParentSize()
                        .zIndex(1f)
                        .padding(borderWidth)
                        .border(BorderStroke(borderWidth, borderColor), shape),
                )
            }
        }
    }
}

@Composable
fun WatchioButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: WatchioButtonVariant = WatchioButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val sizes = LocalWatchioComponentSizes.current
    val type = LocalWatchioTypography.current
    val accent = when (variant) {
        WatchioButtonVariant.Primary -> colors.liveTvAccent
        WatchioButtonVariant.Secondary -> colors.seriesAccent
        WatchioButtonVariant.Ghost -> colors.focusGlow
        WatchioButtonVariant.Danger -> colors.moviesAccent
        WatchioButtonVariant.CompactAction -> colors.liveTvAccent
    }
    val selected = variant == WatchioButtonVariant.Primary || variant == WatchioButtonVariant.Danger
    val buttonBackground = when (variant) {
        WatchioButtonVariant.Ghost -> Color.Transparent
        WatchioButtonVariant.Primary, WatchioButtonVariant.Danger -> colors.selectedButtonSurface
        else -> colors.buttonSurface
    }
    val minHeight = if (variant == WatchioButtonVariant.CompactAction) sizes.compactButtonMinHeight else sizes.buttonMinHeight
    WatchioCard(
        modifier = modifier,
        surfaceRole = WatchioSurfaceRole.Control,
        accent = accent,
        enabled = enabled && !loading,
        minWidth = 0.dp,
        minHeight = minHeight,
        contentDescription = text,
        selected = selected,
        backgroundColor = buttonBackground,
        outlineColor = colors.buttonOutline,
        selectedBackgroundColor = buttonBackground,
        selectedOutlineColor = colors.buttonOutline,
        backgroundAlpha = 1f,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(color = colors.textPrimary, modifier = Modifier.sizeIn(maxWidth = 20.dp, maxHeight = 20.dp))
                Spacer(Modifier.padding(horizontal = spacing.xs))
            }
            Text(
                text = text,
                color = when {
                    !enabled -> colors.textMuted
                    selected -> colors.selectedButtonText
                    else -> colors.buttonText
                },
                style = if (variant == WatchioButtonVariant.CompactAction) type.label else type.cardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WatchioIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val spacing = LocalWatchioSpacing.current
    WatchioCard(
        modifier = modifier,
        surfaceRole = WatchioSurfaceRole.Control,
        enabled = enabled,
        minWidth = 48.dp,
        minHeight = 48.dp,
        contentDescription = contentDescription,
        onClick = onClick,
    ) {
        Box(Modifier.padding(spacing.sm), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun WatchioChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    WatchioCard(
        modifier = modifier,
        surfaceRole = WatchioSurfaceRole.Control,
        accent = if (selected) colors.seriesAccent else colors.focusGlow,
        selected = selected,
        minWidth = 0.dp,
        minHeight = 40.dp,
        contentDescription = text,
        onClick = onClick,
    ) {
        Text(
            text = text,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WatchioPosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val poster = LocalWatchioPosterTokens.current
    WatchioCard(
        modifier = modifier,
        minWidth = poster.minWidth,
        minHeight = 0.dp,
        contentDescription = title,
        onClick = onClick,
    ) {
        Column(Modifier.padding(spacing.sm)) {
            Box(Modifier.fillMaxWidth().aspectRatio(poster.aspectRatio).clip(RoundedCornerShape(poster.cornerRadius)).background(colors.surfaceElevated)) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(poster.aspectRatio).clip(RoundedCornerShape(poster.cornerRadius)),
                    )
                }
            }
            Spacer(Modifier.height(spacing.sm))
            Text(title, color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun WatchioListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    WatchioCard(
        modifier = modifier.fillMaxWidth(),
        minWidth = 0.dp,
        minHeight = LocalWatchioComponentSizes.current.listRowMinHeight,
        contentDescription = title,
        onClick = onClick,
    ) {
        Column(Modifier.padding(spacing.md)) {
            Text(title, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun WatchioScreenHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val type = LocalWatchioTypography.current
    Column(modifier) {
        Text(title, color = colors.textPrimary, style = type.screenTitle)
        if (subtitle != null) {
            Spacer(Modifier.height(spacing.xs))
            Text(subtitle, color = colors.textSecondary, style = type.body)
        }
    }
}

@Composable
fun WatchioLoading(text: String, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = colors.liveTvAccent)
        Spacer(Modifier.height(LocalWatchioSpacing.current.md))
        Text(text, color = colors.textSecondary)
    }
}

@Composable
fun WatchioErrorState(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = colors.textPrimary)
        if (onRetry != null) {
            Spacer(Modifier.height(spacing.md))
            WatchioButton("Retry", onClick = onRetry, variant = WatchioButtonVariant.Secondary)
        }
    }
}

@Composable
fun WatchioEmptyState(message: String, modifier: Modifier = Modifier) {
    Text(message, color = LocalWatchioColors.current.textSecondary, modifier = modifier)
}

@Composable
fun WatchioProgressBar(progress: Float?, modifier: Modifier = Modifier) {
    val colors = LocalWatchioColors.current
    if (progress == null) {
        LinearProgressIndicator(color = colors.liveTvAccent, modifier = modifier)
    } else {
        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, color = colors.liveTvAccent, modifier = modifier)
    }
}

fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}

data class ResumePlaybackRequest(
    val title: String,
    val subtitle: String? = null,
    val resumePositionMs: Long,
    val durationMs: Long? = null,
    val onResume: () -> Unit,
    val onRestart: () -> Unit,
    val onDismiss: () -> Unit,
)

@Composable
fun ResumePlaybackDialog(
    request: ResumePlaybackRequest,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWatchioColors.current
    val spacing = LocalWatchioSpacing.current
    val typography = LocalWatchioTypography.current
    val radii = LocalWatchioRadii.current
    val resumeFocus = remember { FocusRequester() }

    BackHandler(onBack = request.onDismiss)

    LaunchedEffect(Unit) {
        resumeFocus.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.playerOverlay.copy(alpha = 0.75f))
            .testTag("resume-dialog-backdrop"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = modifier
                .widthIn(min = 360.dp, max = 500.dp)
                .padding(24.dp)
                .testTag("resume-playback-dialog"),
            shape = RoundedCornerShape(radii.lg),
            color = colors.dialogSurface,
            border = LocalWatchioAppearance.current.surfaces.outlineWidthDp
                .takeIf { it > 0f }
                ?.let { BorderStroke(it.dp, LocalWatchioAppearance.current.surfaces.outlineColor.toComposeColor()) },
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Resume Playback",
                    style = typography.screenTitle,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("resume-dialog-title"),
                )
                Spacer(Modifier.height(spacing.sm))
                Text(
                    text = request.title,
                    style = typography.cardTitle,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("resume-dialog-content-title"),
                )
                if (!request.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(spacing.xs))
                    Text(
                        text = request.subtitle,
                        style = typography.body,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("resume-dialog-subtitle"),
                    )
                }
                Spacer(Modifier.height(spacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    WatchioFocusableCard(
                        title = "Resume\n${formatPlaybackTime(request.resumePositionMs)}",
                        accent = colors.moviesAccent,
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .focusRequester(resumeFocus)
                            .testTag("resume-dialog-resume-button"),
                        onClick = request.onResume,
                    )
                    WatchioFocusableCard(
                        title = "Restart\nFrom Beginning",
                        accent = colors.focusGlow,
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .testTag("resume-dialog-restart-button"),
                        onClick = request.onRestart,
                    )
                }
            }
        }
    }
}

