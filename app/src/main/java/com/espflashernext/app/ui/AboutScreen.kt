package com.espflashernext.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutTabContent(innerPadding: PaddingValues) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.1.0"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BrandHero(version = version)
        }

        item {
            SectionLabel(icon = AppIcon.CODE, text = "资源与支持")
        }
        item {
            GlassCard(padding = PaddingValues(4.dp)) {
                AboutLinkRow(
                    icon = AppIcon.CODE,
                    tint = scheme.primary,
                    title = "项目主页",
                    summary = "github.com/6ef1c6c/ESP-Flasher-NEXT",
                    onClick = {
                        uriHandler.openUri("https://github.com/6ef1c6c/ESP-Flasher-NEXT")
                    },
                )
                LinkDivider()
                AboutLinkRow(
                    icon = AppIcon.DOCUMENT,
                    tint = AppColors.Emerald,
                    title = "开源许可证",
                    summary = "GNU AGPL-3.0",
                    onClick = {
                        uriHandler.openUri("https://github.com/6ef1c6c/ESP-Flasher-NEXT/blob/main/LICENSE")
                    },
                )
                LinkDivider()
                AboutLinkRow(
                    icon = AppIcon.CHAT,
                    tint = AppColors.Amber,
                    title = "问题反馈",
                    summary = "GitHub Issues",
                    onClick = {
                        uriHandler.openUri("https://github.com/6ef1c6c/ESP-Flasher-NEXT/issues")
                    },
                )
            }
        }

        item {
            SectionLabel(icon = AppIcon.SPARKLE, text = "技术栈")
        }
        item {
            GlassCard(padding = PaddingValues(18.dp)) {
                TechRow("界面框架", "Miuix 0.9.4")
                TechRow("串口驱动", "usb-serial-for-android")
                TechRow("UI 引擎", "Jetpack Compose")
            }
        }

        item {
            GlassCard(padding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    IconBadge(
                        icon = AppIcon.INFO,
                        tint = muted,
                        size = 34.dp,
                        iconSize = 17.dp,
                        corner = 11.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "免责声明",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "刷写固件存在风险。请确认芯片型号、固件文件与写入偏移，并保证供电稳定。" +
                                "本项目与 Espressif Systems、小米公司均无隶属关系。",
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp,
                            color = muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandHero(version: String) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = Color(0xFF4F46E5).copy(alpha = 0.22f),
                spotColor = Color(0xFF7C3AED).copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2563EB), Color(0xFF4F46E5), Color(0xFF7C3AED)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f)),
                ),
                shape = shape,
            )
            .padding(20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(
                        icon = AppIcon.BOLT,
                        tint = Color.White,
                        size = 28.dp,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ESP Flasher NEXT",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Android 上的 ESP32 / ESP8266 固件刷写工具",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.80f),
                        lineHeight = 16.sp,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroPill("版本 $version")
                Spacer(Modifier.width(8.dp))
                HeroPill("USB OTG · 免 root")
            }
        }
    }
}

@Composable
private fun HeroPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.18f))
            .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: AppIcon,
    tint: Color,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            tint = tint,
            size = 38.dp,
            iconSize = 19.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                fontSize = 11.sp,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Glyph(
            icon = AppIcon.CHEVRON_RIGHT,
            tint = scheme.onSurfaceVariantSummary,
            size = 16.dp,
            strokeWidth = 1.9.dp,
        )
    }
}

@Composable
private fun LinkDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 64.dp)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.55f)),
    )
}

@Composable
private fun TechRow(label: String, value: String) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = scheme.onSurfaceVariantSummary,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
