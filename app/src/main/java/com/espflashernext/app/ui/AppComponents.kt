package com.espflashernext.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

object AppColors {
    val Blue = Color(0xFF3B82F6)
    val Cyan = Color(0xFF06B6D4)
    val Violet = Color(0xFF8B5CF6)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFF43F5E)
    val Slate = Color(0xFF94A3B8)
}

val FlashBaudRates = listOf(115_200, 230_400, 460_800, 921_600)
val SerialBaudRates = listOf(9_600, 115_200, 230_400, 460_800, 921_600)

@Composable
fun AppPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val background = backgroundColor ?: scheme.surfaceContainer
    Box(
        modifier = modifier
            .clip(shape)
            .background(background, shape),
        content = content,
    )
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    AppPanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            content = content,
        )
    }
}

@Composable
fun AppBottomBar(
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    AppPanel(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        backgroundColor = scheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (tab in AppTab.entries) {
                val selected = selectedTab == tab
                val itemShape = RoundedCornerShape(22.dp)
                val tint = if (selected) scheme.primary else scheme.onSurfaceVariantSummary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(itemShape)
                        .background(if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent)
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
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    height: Dp = 52.dp,
) {
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val contentColor = if (enabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.38f)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.12f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Glyph(
                icon = icon,
                tint = contentColor,
                size = 18.dp,
                strokeWidth = 2.0.dp,
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = contentColor,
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
    val shape = RoundedCornerShape(12.dp)
    val alpha = if (enabled) 1f else 0.42f
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(resolvedContainer.copy(alpha = resolvedContainer.alpha * alpha))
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
fun RoundIconButton(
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
    val scheme = MiuixTheme.colorScheme
    val resolvedTint = tint ?: scheme.onSurface
    val container = containerColor ?: scheme.surfaceContainerHigh
    val alpha = if (enabled) 1f else 0.38f
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container)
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
fun PrimaryIconButton(
    icon: AppIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
) {
    val scheme = MiuixTheme.colorScheme
    val container = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.12f)
    val contentColor = if (enabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.38f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(
            icon = icon,
            tint = contentColor,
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
            .background(container),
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
        scheme.primary.copy(alpha = 0.14f)
    } else {
        scheme.onSurface.copy(alpha = 0.06f)
    }
    val foreground = if (selected) scheme.primary else scheme.onSurface
    Box(
        modifier = modifier
            .clip(shape)
            .background(background.copy(alpha = background.alpha * alpha))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 13.dp,
                vertical = if (compact) 5.dp else 7.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = foreground.copy(alpha = if (enabled) 1f else 0.42f),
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.onSurface.copy(alpha = 0.05f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (option in options) {
            val isSelected = option == selected
            val itemShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(
                        if (isSelected) {
                            scheme.primary.copy(alpha = if (enabled) 1f else 0.5f)
                        } else {
                            Color.Transparent
                        },
                    )
                    .clickable(enabled = enabled) { onSelect(option) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    color = (if (isSelected) scheme.onPrimary else scheme.onSurfaceVariantSummary)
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
fun BaudSelector(
    label: String,
    rate: Int,
    options: List<Int>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val shape = RoundedCornerShape(14.dp)
    val alpha = if (enabled) 1f else 0.5f
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(shape)
                .background(scheme.onSurface.copy(alpha = 0.055f * alpha))
                .clickable(enabled = enabled) { expanded = !expanded }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                color = muted.copy(alpha = muted.alpha * alpha),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(
                text = rate.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                color = scheme.onSurface.copy(alpha = alpha),
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Text("bps", fontSize = 10.5.sp, color = muted.copy(alpha = muted.alpha * alpha))
            Spacer(Modifier.width(6.dp))
            Glyph(
                icon = if (expanded) AppIcon.CHEVRON_UP else AppIcon.CHEVRON_DOWN,
                tint = muted.copy(alpha = muted.alpha * alpha),
                size = 16.dp,
                strokeWidth = 1.9.dp,
            )
        }
        if (expanded && enabled) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .padding(4.dp),
            ) {
                for (option in options) {
                    val selected = option == rate
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable(enabled = enabled) {
                                expanded = false
                                onSelect(option)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = option.toString(),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            fontFamily = FontFamily.Monospace,
                            color = if (selected) scheme.primary else scheme.onSurface,
                        )
                        Spacer(Modifier.weight(1f))
                        Text("bps", fontSize = 10.5.sp, color = muted)
                        if (selected) {
                            Spacer(Modifier.width(8.dp))
                            Glyph(icon = AppIcon.CHECK, tint = scheme.primary, size = 16.dp, strokeWidth = 2.0.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorNotice(
    error: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.errorContainer)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Glyph(icon = AppIcon.WARNING, tint = scheme.error, size = 20.dp, strokeWidth = 1.9.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "操作失败",
                color = scheme.error,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = error,
                color = scheme.onErrorContainer,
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
                tint = scheme.onErrorContainer,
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
