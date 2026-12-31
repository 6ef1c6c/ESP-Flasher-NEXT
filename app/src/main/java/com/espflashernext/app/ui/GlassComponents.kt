package com.espflashernext.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

val LocalGlassEffects = staticCompositionLocalOf { true }

object AppColors {
    val Blue = Color(0xFF3B82F6)
    val Cyan = Color(0xFF06B6D4)
    val Violet = Color(0xFF8B5CF6)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFF43F5E)
    val Slate = Color(0xFF94A3B8)
}

val BrandGradient: Brush = Brush.linearGradient(
    colors = listOf(Color(0xFF2F7DFF), Color(0xFF06B6D4)),
)

val FlashBaudRates = listOf(115_200, 230_400, 460_800, 921_600)
val SerialBaudRates = listOf(9_600, 74_880, 115_200, 230_400, 460_800, 921_600)

fun formatBaud(rate: Int): String = when (rate) {
    9_600 -> "9.6k"
    74_880 -> "74.88k"
    115_200 -> "115.2k"
    230_400 -> "230.4k"
    460_800 -> "460.8k"
    921_600 -> "921.6k"
    else -> "${rate / 1000}k"
}

@Composable
fun LiquidBackground(modifier: Modifier = Modifier) {
    val dark = LocalIsDarkTheme.current
    val effects = LocalGlassEffects.current
    val baseColors = if (dark) {
        listOf(Color(0xFF050914), Color(0xFF0A1426), Color(0xFF060B16))
    } else {
        listOf(Color(0xFFF1F6FF), Color(0xFFFAFCFF), Color(0xFFEEF4FF))
    }
    Box(modifier = modifier.background(Brush.verticalGradient(baseColors))) {
        if (effects) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                fun glow(cx: Float, cy: Float, radius: Float, color: Color, alpha: Float) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                color.copy(alpha = alpha),
                                color.copy(alpha = alpha * 0.35f),
                                Color.Transparent,
                            ),
                            center = Offset(w * cx, h * cy),
                            radius = radius,
                        ),
                    )
                }
                if (dark) {
                    glow(0.08f, 0.06f, w * 1.10f, AppColors.Blue, 0.40f)
                    glow(1.05f, 0.28f, w * 0.95f, AppColors.Cyan, 0.24f)
                    glow(-0.05f, 0.72f, w * 1.0f, AppColors.Violet, 0.28f)
                    glow(1.0f, 0.96f, w * 0.9f, AppColors.Blue, 0.22f)
                } else {
                    glow(0.05f, 0.05f, w * 1.10f, AppColors.Blue, 0.22f)
                    glow(1.05f, 0.25f, w * 0.95f, AppColors.Cyan, 0.18f)
                    glow(-0.05f, 0.75f, w * 1.0f, AppColors.Violet, 0.16f)
                    glow(1.0f, 0.96f, w * 0.9f, AppColors.Blue, 0.14f)
                }
            }
        }
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalIsDarkTheme.current
    val effects = LocalGlassEffects.current
    val scheme = MiuixTheme.colorScheme
    val fillBrush: Brush = if (effects) {
        Brush.linearGradient(
            colors = if (dark) {
                listOf(
                    Color(0xFF1C2942).copy(alpha = 0.78f),
                    Color(0xFF0C1527).copy(alpha = 0.64f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFFF4F8FF).copy(alpha = 0.68f),
                )
            },
        )
    } else {
        Brush.linearGradient(listOf(scheme.surfaceContainer, scheme.surfaceContainer))
    }
    val borderBrush = Brush.linearGradient(
        colors = if (effects) {
            if (dark) {
                listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.04f))
            } else {
                listOf(Color.White.copy(alpha = 0.95f), Color(0xFFB6C6DD).copy(alpha = 0.35f))
            }
        } else {
            listOf(scheme.dividerLine, scheme.dividerLine)
        },
    )
    Box(
        modifier = modifier
            .shadow(
                elevation = if (effects) 16.dp else 0.dp,
                shape = shape,
                ambientColor = if (dark) {
                    Color.Black.copy(alpha = 0.42f)
                } else {
                    Color(0xFF1E3A8A).copy(alpha = 0.10f)
                },
                spotColor = if (dark) {
                    Color.Black.copy(alpha = 0.50f)
                } else {
                    Color(0xFF1E3A8A).copy(alpha = 0.14f)
                },
            )
            .clip(shape)
            .background(fillBrush, shape)
            .border(if (dark) 0.8.dp else 1.dp, borderBrush, shape),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassPanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            content = content,
        )
    }
}

@Composable
fun GlassBottomBar(
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    GlassPanel(modifier = modifier, shape = RoundedCornerShape(32.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val itemShape = RoundedCornerShape(24.dp)
                val tint = if (selected) scheme.primary else scheme.onSurfaceVariantSummary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(itemShape)
                        .background(if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .then(
                            if (selected) {
                                Modifier.border(0.8.dp, scheme.primary.copy(alpha = 0.22f), itemShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(
                            icon = tabIcon(tab),
                            tint = tint,
                            size = 21.dp,
                            strokeWidth = if (selected) 2.0.dp else 1.7.dp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab): AppIcon = when (tab) {
    AppTab.FLASH -> AppIcon.BOLT
    AppTab.MONITOR -> AppIcon.TERMINAL
    AppTab.SETTINGS -> AppIcon.SLIDERS
    AppTab.ABOUT -> AppIcon.INFO
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    val dark = LocalIsDarkTheme.current
    val displayColor = if (dark) {
        color
    } else {
        Color(color.red * 0.72f, color.green * 0.72f, color.blue * 0.72f, 1f)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.24f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(displayColor, CircleShape),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = displayColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    height: Dp = 54.dp,
) {
    val shape = RoundedCornerShape(18.dp)
    val disabledBrush = Brush.linearGradient(
        listOf(Color(0xFF64748B).copy(alpha = 0.55f), Color(0xFF94A3B8).copy(alpha = 0.40f)),
    )
    Row(
        modifier = modifier
            .height(height)
            .shadow(
                elevation = if (enabled) 12.dp else 0.dp,
                shape = shape,
                ambientColor = Color(0xFF2563EB).copy(alpha = 0.28f),
                spotColor = Color(0xFF2563EB).copy(alpha = 0.34f),
            )
            .clip(shape)
            .background(if (enabled) BrandGradient else disabledBrush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Glyph(
                icon = icon,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.7f),
                size = 18.dp,
                strokeWidth = 2.0.dp,
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = Color.White.copy(alpha = if (enabled) 1f else 0.7f),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    height: Dp = 44.dp,
    containerColor: Color? = null,
    contentColor: Color? = null,
) {
    val scheme = MiuixTheme.colorScheme
    val resolvedContainer = containerColor ?: scheme.onSurface.copy(alpha = 0.06f)
    val resolvedContent = contentColor ?: scheme.onSurface
    val shape = RoundedCornerShape(14.dp)
    val alpha = if (enabled) 1f else 0.42f
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(resolvedContainer.copy(alpha = resolvedContainer.alpha * alpha))
            .border(0.8.dp, resolvedContent.copy(alpha = 0.10f * alpha), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Glyph(
                icon = icon,
                tint = resolvedContent.copy(alpha = alpha),
                size = 16.dp,
                strokeWidth = 1.9.dp,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = resolvedContent.copy(alpha = alpha),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun GlassIconButton(
    icon: AppIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    containerColor: Color? = null,
    shape: Shape = CircleShape,
) {
    val dark = LocalIsDarkTheme.current
    val resolvedTint = tint ?: MiuixTheme.colorScheme.onSurface
    val container = containerColor ?: if (dark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    val borderColor = if (dark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color(0xFFB6C6DD).copy(alpha = 0.35f)
    }
    val alpha = if (enabled) 1f else 0.38f
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container)
            .border(0.8.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(
            icon = icon,
            tint = resolvedTint.copy(alpha = alpha),
            size = iconSize,
            strokeWidth = 1.9.dp,
        )
    }
}

@Composable
fun GradientIconButton(
    icon: AppIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
) {
    val disabledBrush = Brush.linearGradient(
        listOf(Color(0xFF64748B).copy(alpha = 0.50f), Color(0xFF94A3B8).copy(alpha = 0.35f)),
    )
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = CircleShape,
                ambientColor = Color(0xFF2563EB).copy(alpha = 0.25f),
                spotColor = Color(0xFF2563EB).copy(alpha = 0.30f),
            )
            .clip(CircleShape)
            .background(if (enabled) BrandGradient else disabledBrush)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(
            icon = icon,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.7f),
            size = iconSize,
            strokeWidth = 2.1.dp,
        )
    }
}

@Composable
fun IconBadge(
    icon: AppIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    container: Color = tint.copy(alpha = 0.14f),
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
    corner: Dp = 14.dp,
    strokeWidth: Dp = 1.9.dp,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container)
            .border(0.8.dp, tint.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(
            icon = icon,
            tint = tint,
            size = iconSize,
            strokeWidth = strokeWidth,
        )
    }
}

@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val alpha = if (enabled) 1f else 0.42f
    val background = if (selected) {
        scheme.primary.copy(alpha = 0.16f)
    } else {
        scheme.onSurface.copy(alpha = 0.055f)
    }
    val foreground = if (selected) scheme.primary else scheme.onSurface
    Box(
        modifier = modifier
            .clip(shape)
            .background(background.copy(alpha = background.alpha * alpha))
            .then(
                if (selected) {
                    Modifier.border(1.dp, scheme.primary.copy(alpha = 0.45f * alpha), shape)
                } else {
                    Modifier.border(0.7.dp, foreground.copy(alpha = 0.08f * alpha), shape)
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 13.dp,
                vertical = if (compact) 5.dp else 7.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = foreground.copy(alpha = foreground.alpha * alpha),
            fontSize = if (compact) 11.sp else 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MiuixTheme.colorScheme
    val dark = LocalIsDarkTheme.current
    val trackShape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(scheme.onSurface.copy(alpha = if (dark) 0.07f else 0.05f))
            .border(0.8.dp, scheme.onSurface.copy(alpha = 0.06f), trackShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val itemShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(
                        if (isSelected) {
                            if (dark) Color.White.copy(alpha = 0.12f) else Color.White
                        } else {
                            Color.Transparent
                        },
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(0.8.dp, scheme.primary.copy(alpha = 0.28f), itemShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = enabled) { onSelect(option) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    color = (if (isSelected) scheme.primary else scheme.onSurfaceVariantSummary)
                        .copy(alpha = if (enabled) 1f else 0.5f),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SectionLabel(
    icon: AppIcon,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(start = 6.dp, top = 6.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(
            icon = icon,
            tint = MiuixTheme.colorScheme.primary,
            size = 14.dp,
            strokeWidth = 2.0.dp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color? = null,
    icon: AppIcon? = null,
) {
    val shape = RoundedCornerShape(50)
    val resolvedColor = color ?: MiuixTheme.colorScheme.primary
    val contentColor = resolvedColor.copy(alpha = if (enabled) 1f else 0.35f)
    Row(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        if (icon != null) {
            Spacer(Modifier.width(3.dp))
            Glyph(icon = icon, tint = contentColor, size = 14.dp, strokeWidth = 2.0.dp)
        }
    }
}

@Composable
fun InsetDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.65f)),
    )
}


@Composable
fun ErrorNotice(
    error: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val titleColor = if (dark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(if (dark) Color(0xFF2B131B) else Color(0xFFFFF1F2))
            .border(1.dp, AppColors.Rose.copy(alpha = 0.32f), shape)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Glyph(icon = AppIcon.WARNING, tint = AppColors.Rose, size = 20.dp, strokeWidth = 1.9.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "操作失败",
                color = titleColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = error,
                color = scheme.onSurface,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(
                icon = AppIcon.CLOSE,
                tint = scheme.onSurfaceVariantSummary,
                size = 14.dp,
                strokeWidth = 2.0.dp,
            )
        }
    }
}

fun Modifier.dashedRoundBorder(
    color: Color,
    radius: Dp,
    strokeWidth: Dp = 1.2.dp,
): Modifier = drawBehind {
    val sw = strokeWidth.toPx()
    val dash = 8.dp.toPx()
    val gap = 6.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(sw / 2f, sw / 2f),
        size = Size(size.width - sw, size.height - sw),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(
            width = sw,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f),
        ),
    )
}
