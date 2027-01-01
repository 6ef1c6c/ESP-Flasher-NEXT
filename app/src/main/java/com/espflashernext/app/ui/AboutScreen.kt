package com.espflashernext.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
            AppCard(padding = PaddingValues(4.dp)) {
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
            AppCard(padding = PaddingValues(18.dp)) {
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
                            text = "刷写固件存在风险。请确认芯片型号、固件文件与写入偏移，并保证供电稳定。",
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
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    AppCard(padding = PaddingValues(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(
                icon = AppIcon.BOLT,
                tint = scheme.onPrimaryContainer,
                container = scheme.primaryContainer,
                size = 54.dp,
                iconSize = 28.dp,
                corner = 18.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ESP Flasher NEXT",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Android 上的 ESP32 开发板工具箱",
                    fontSize = 11.5.sp,
                    color = muted,
                    lineHeight = 16.sp,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        HeroPill("版本 $version")
    }
}

@Composable
private fun HeroPill(text: String) {
    val scheme = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(scheme.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            color = scheme.onSurface,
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
