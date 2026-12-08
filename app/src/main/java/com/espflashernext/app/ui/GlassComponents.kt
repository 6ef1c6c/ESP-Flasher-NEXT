package com.espflashernext.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

val LocalGlassEffects = staticCompositionLocalOf { true }

@Composable
fun LiquidBackground(modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val effects = LocalGlassEffects.current
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    colors.background,
                    colors.surfaceVariant.copy(alpha = 0.55f),
                    colors.background,
                ),
            ),
        ),
    ) {
        if (effects) {
            LiquidBlob(colors.primary, 280.dp, (-100).dp, (-80).dp)
            LiquidBlob(colors.secondary, 240.dp, 180.dp, 120.dp)
            LiquidBlob(colors.tertiaryContainer, 220.dp, (-80).dp, 520.dp)
        }
    }
}

@Composable
private fun LiquidBlob(color: Color, size: Dp, x: Dp, y: Dp) {
    Box(
        modifier = Modifier
            .offset(x = x, y = y)
            .size(size)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.38f),
                        color.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                ),
            ),
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val effects = LocalGlassEffects.current
    val shape = RoundedCornerShape(22.dp)
    val color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (effects) 0.58f else 0.96f)
    val border = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (effects) 0.50f else 0.16f),
            Color.White.copy(alpha = 0.06f),
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (effects) 14.dp else 0.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .clip(shape)
            .background(color, shape)
            .border(0.7.dp, border, shape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(insideMargin),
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
    val effects = LocalGlassEffects.current
    val shape = RoundedCornerShape(30.dp)
    val color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (effects) 0.72f else 0.96f)
    val border = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (effects) 0.55f else 0.16f),
            Color.White.copy(alpha = 0.05f),
        ),
    )

    Row(
        modifier = modifier
            .shadow(
                elevation = if (effects) 20.dp else 0.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(color, shape)
            .border(0.7.dp, border, shape)
            .height(62.dp)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppTab.entries.forEach { tab ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        if (selectedTab == tab) {
                            MiuixTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            Color.Transparent
                        },
                    )
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .background(
                                if (selectedTab == tab) MiuixTheme.colorScheme.primary else Color.Transparent,
                                CircleShape,
                            ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedTab == tab) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun GlassChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceVariant,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) {
                MiuixTheme.colorScheme.onPrimary
            } else {
                MiuixTheme.colorScheme.onSurface
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun GlassSectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}
