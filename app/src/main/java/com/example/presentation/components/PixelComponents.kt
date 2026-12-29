package com.example.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.BorderDark
import com.example.ui.theme.BorderLight
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.DeepBackground
import com.example.ui.theme.DirtBrown
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.GrassGreenLight
import com.example.ui.theme.PanelBackground
import com.example.ui.theme.RedstoneDark
import com.example.ui.theme.RedstoneError
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.StoneGray
import com.example.ui.theme.StoneGrayDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Draws a tiled dark Minecraft deepslate block texture behind content for subtle depth
 * while keeping foreground typography completely crisp and readable.
 */
@Composable
fun PixelBlockBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tileBitmap = ImageBitmap.imageResource(id = R.drawable.img_bg_stone_tile_1798290009177)
    val tileBrush = remember(tileBitmap) {
        ShaderBrush(ImageShader(tileBitmap, TileMode.Repeated, TileMode.Repeated))
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepBackground)
            .drawBehind {
                drawRect(brush = tileBrush, alpha = 0.28f)
                drawRect(color = DeepBackground.copy(alpha = 0.35f))
            },
        content = content
    )
}

/**
 * Draws authentic Minecraft beveled inventory border (bright top/left, dark bottom/right).
 */
fun Modifier.pixelBevelBorder(
    topLeftColor: Color = BorderLight,
    bottomRightColor: Color = BorderDark,
    outerColor: Color = BorderDark,
    thickness: Dp = 2.dp
): Modifier = this
    .border(BorderStroke(thickness, outerColor), RectangleShape)
    .drawBehind {
        val px = thickness.toPx()
        // Top highlight
        drawRect(topLeftColor, Offset(px, px), Size(size.width - px * 2, px))
        // Left highlight
        drawRect(topLeftColor, Offset(px, px), Size(px, size.height - px * 2))
        // Bottom shadow
        drawRect(bottomRightColor, Offset(px, size.height - px * 2), Size(size.width - px * 2, px))
        // Right shadow
        drawRect(bottomRightColor, Offset(size.width - px * 2, px), Size(px, size.height - px * 2))
    }

enum class PixelButtonStyle {
    PRIMARY,    // Grass Green
    ACCENT,     // Gold
    SECONDARY,  // Stone Gray
    DANGER,     // Redstone
    DIRT        // Dirt Brown
}

/**
 * Blocky Minecraft inventory button with tactile press offset animation and >= 48dp touch target.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) 3.dp else 0.dp,
        animationSpec = tween(durationMillis = 60),
        label = "pixel_btn_offset"
    )

    val (bg, topHighlight, bottomShadow, textColor) = when (style) {
        PixelButtonStyle.PRIMARY -> QuadColor(GrassGreen, GrassGreenLight, DarkGreen, TextPrimary)
        PixelButtonStyle.ACCENT -> QuadColor(GoldAccent, Color(0xFFF6D97A), GoldDark, BorderDark)
        PixelButtonStyle.SECONDARY -> QuadColor(StoneGray, Color(0xFF9F9F9F), StoneGrayDark, TextPrimary)
        PixelButtonStyle.DANGER -> QuadColor(RedstoneError, Color(0xFFFF7A6B), RedstoneDark, TextPrimary)
        PixelButtonStyle.DIRT -> QuadColor(DirtBrown, Color(0xFF9B6F4C), Color(0xFF472F1C), TextPrimary)
    }

    val appliedModifier = modifier
        .let { if (testTag != null) it.testTag(testTag) else it }
        .heightIn(min = 48.dp)

    Box(
        modifier = appliedModifier
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = TextPrimary.copy(alpha = 0.25f)),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.45f)
    ) {
        // Hard blocky drop shadow layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 0.dp, y = 4.dp)
                .background(BorderDark)
        )
        // Main button face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .offset(y = pressOffset)
                .background(bg)
                .pixelBevelBorder(
                    topLeftColor = if (isPressed) bottomShadow else topHighlight,
                    bottomRightColor = if (isPressed) topHighlight else bottomShadow,
                    outerColor = BorderDark,
                    thickness = 2.dp
                )
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class QuadColor(
    val bg: Color,
    val highlight: Color,
    val shadow: Color,
    val content: Color
)

/**
 * Container styled like a Minecraft crafting/inventory panel with hard shadow.
 */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    accentBorder: Color? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 3.dp)
                .background(BorderDark.copy(alpha = 0.85f))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerColor)
                .pixelBevelBorder(
                    topLeftColor = accentBorder ?: BorderLight,
                    bottomRightColor = BorderDark,
                    outerColor = accentBorder ?: BorderDark,
                    thickness = 2.dp
                )
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Interactive inventory slot card supporting selection highlight and ripple feedback.
 */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val bgColor = if (selected) DarkGreen.copy(alpha = 0.85f) else PanelBackground
    val highlight = if (selected) GoldAccent else BorderLight
    val outer = if (selected) GoldAccent else BorderDark

    val baseModifier = modifier
        .let { if (testTag != null) it.testTag(testTag) else it }

    Box(modifier = baseModifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.dp, y = 3.dp)
                .background(BorderDark.copy(alpha = 0.9f))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .pixelBevelBorder(
                    topLeftColor = highlight,
                    bottomRightColor = if (selected) GoldDark else BorderDark,
                    outerColor = outer,
                    thickness = 2.dp
                )
                .let {
                    if (onClick != null) {
                        it.clickable(
                            role = Role.Button,
                            onClick = onClick
                        )
                    } else {
                        it
                    }
                }
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Segmented Minecraft XP-bar style progress indicator with optional indeterminate shimmer.
 */
@Composable
fun PixelProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    barColor: Color = GrassGreen,
    trackColor: Color = SlotBackground,
    segments: Int = 16,
    height: Dp = 20.dp,
    indeterminate: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "pixel_progress_pulse")
    val pulsePos by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_pos"
    )

    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(trackColor)
            .pixelBevelBorder(
                topLeftColor = BorderDark,
                bottomRightColor = BorderLight,
                outerColor = BorderDark,
                thickness = 2.dp
            )
            .padding(3.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gap = 3.dp.toPx()
            val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val filledCount = (clamped * segments).toInt()
            for (i in 0 until segments) {
                val x = i * (segWidth + gap)
                val isLit = if (indeterminate) {
                    val activeIdx = (pulsePos * segments).toInt()
                    val dist = (i - activeIdx + segments) % segments
                    dist in 0..3
                } else {
                    i < filledCount
                }
                if (isLit) {
                    drawRect(barColor, Offset(x, 0f), Size(segWidth, size.height))
                    // Bright pixel top edge sheen
                    drawRect(
                        color = Color.White.copy(alpha = 0.35f),
                        topLeft = Offset(x, 0f),
                        size = Size(segWidth, size.height * 0.28f)
                    )
                } else {
                    drawRect(Color(0xFF2B2B2B), Offset(x, 0f), Size(segWidth, size.height))
                }
            }
        }
    }
}

/**
 * Framed square icon slot reminiscent of Minecraft hotbar icons.
 */
@Composable
fun PixelIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    containerColor: Color = SlotBackground,
    tint: Color = GoldAccent,
    boxSize: Dp = 40.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .background(containerColor)
            .pixelBevelBorder(
                topLeftColor = BorderDark,
                bottomRightColor = BorderLight,
                outerColor = BorderDark,
                thickness = 2.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Crisp blocky badge for profiles, statuses, retries, and offline indicator.
 */
@Composable
fun PixelBadge(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = DarkGreen,
    contentColor: Color = TextPrimary,
    borderColor: Color = GrassGreen
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .border(BorderStroke(1.5.dp, borderColor), RectangleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pixel-styled confirmation or info dialog with sharp borders.
 */
@Composable
fun PixelDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "Batal",
    confirmStyle: PixelButtonStyle = PixelButtonStyle.PRIMARY
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PixelPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            accentBorder = GoldAccent,
            contentPadding = PaddingValues(18.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = GoldAccent
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelButton(
                    text = dismissText,
                    onClick = onDismiss,
                    style = PixelButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f),
                    testTag = "dialog_cancel_button"
                )
                PixelButton(
                    text = confirmText,
                    onClick = onConfirm,
                    style = confirmStyle,
                    modifier = Modifier.weight(1f),
                    testTag = "dialog_confirm_button"
                )
            }
        }
    }
}

/**
 * Minecraft lever-style pixel toggle switch with >= 48dp accessible hit area.
 */
@Composable
fun PixelToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Toggle",
    testTag: String? = null
) {
    Box(
        modifier = modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .minimumInteractiveComponentSize()
            .semantics { this.contentDescription = contentDescription }
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(28.dp)
                .background(if (checked) DarkGreen else SlotBackground)
                .pixelBevelBorder(
                    topLeftColor = BorderDark,
                    bottomRightColor = BorderLight,
                    outerColor = if (checked) GrassGreen else BorderDark,
                    thickness = 2.dp
                )
                .padding(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .size(22.dp)
                    .background(if (checked) GoldAccent else StoneGray)
                    .pixelBevelBorder(
                        topLeftColor = if (checked) Color(0xFFF6D97A) else Color(0xFFA0A0A0),
                        bottomRightColor = if (checked) GoldDark else StoneGrayDark,
                        outerColor = BorderDark,
                        thickness = 1.5.dp
                    )
            )
        }
    }
}

/**
 * Pixel-styled slider wrapper with Gold thumb and Grass Green active track.
 */
@Composable
fun PixelSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier.let { if (testTag != null) it.testTag(testTag) else it },
        colors = SliderDefaults.colors(
            thumbColor = GoldAccent,
            activeTrackColor = GrassGreen,
            inactiveTrackColor = SlotBackground,
            activeTickColor = DarkGreen,
            inactiveTickColor = StoneGrayDark
        )
    )
}

data class PixelNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0
)

/**
 * Bottom navigation bar styled like a Minecraft hotbar with safe navigation bar insets.
 */
@Composable
fun PixelBottomNavigation(
    items: List<PixelNavItem>,
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF1C1C1C),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(BorderLight, Offset.Zero, Size(size.width, 2.dp.toPx()))
                }
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEach { item ->
                    val selected = currentRoute == item.route
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag(item.testTag)
                            .background(if (selected) DarkGreen else SlotBackground)
                            .pixelBevelBorder(
                                topLeftColor = if (selected) GoldAccent else BorderDark,
                                bottomRightColor = if (selected) GoldDark else BorderLight,
                                outerColor = if (selected) GoldAccent else BorderDark,
                                thickness = if (selected) 2.dp else 1.5.dp
                            )
                            .clickable(role = Role.Tab) { onSelect(item.route) }
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = if (selected) GoldAccent else TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (item.badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-4).dp)
                                            .background(RedstoneError)
                                            .border(1.dp, BorderDark)
                                            .padding(horizontal = 3.dp)
                                    ) {
                                        Text(
                                            text = item.badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Simple animated rotating pixel cube indicator used during FFmpeg encoding.
 */
@Composable
fun PixelCraftingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val transition = rememberInfiniteTransition(label = "crafting_spinner")
    val step by transition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_step"
    )
    Canvas(modifier = modifier.size(size)) {
        val activeIndex = step.toInt() % 4
        val half = this.size.width / 2f
        val gap = 3.dp.toPx()
        val cell = half - gap
        val coords = listOf(
            Offset(0f, 0f),
            Offset(half + gap / 2f, 0f),
            Offset(half + gap / 2f, half + gap / 2f),
            Offset(0f, half + gap / 2f)
        )
        val palette = listOf(GrassGreen, GoldAccent, GrassGreenLight, DirtBrown)
        coords.forEachIndexed { idx, offset ->
            val lit = idx == activeIndex
            drawRect(
                color = if (lit) palette[idx] else Color(0xFF2F2F2F),
                topLeft = offset,
                size = Size(cell, cell)
            )
            if (lit) {
                drawRect(
                    color = Color.White.copy(alpha = 0.3f),
                    topLeft = offset,
                    size = Size(cell, cell * 0.25f)
                )
            }
        }
    }
}
