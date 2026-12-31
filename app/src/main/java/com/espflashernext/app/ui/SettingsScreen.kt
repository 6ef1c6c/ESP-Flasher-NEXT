package com.espflashernext.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsTabContent(
    state: FlashUiState,
    viewModel: FlashViewModel,
    innerPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionLabel(icon = AppIcon.BOLT, text = "刷写")
        }
        item {
            GlassCard(padding = PaddingValues(18.dp)) {
                Text(
                    text = "默认串口速度",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    options = FlashBaudRates,
                    selected = state.baudRate,
                    label = { formatBaud(it) },
                    onSelect = viewModel::setBaudRate,
                    enabled = !state.isFlashing,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "MD5 校验",
                    summary = "写入完成后由芯片计算并比对 Flash 的 MD5",
                    checked = state.verify,
                    enabled = !state.isFlashing,
                    onCheckedChange = viewModel::setVerify,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "自动复位",
                    summary = "连接时通过 DTR/RTS 自动进入下载模式",
                    checked = state.autoReset,
                    enabled = !state.isFlashing,
                    onCheckedChange = viewModel::setAutoReset,
                )
            }
        }

        item {
            SectionLabel(icon = AppIcon.TERMINAL, text = "串口")
        }
        item {
            GlassCard(padding = PaddingValues(18.dp)) {
                Text(
                    text = "默认波特率",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SerialBaudRates.forEach { rate ->
                        SelectChip(
                            label = formatBaud(rate),
                            selected = state.monitor.baudRate == rate,
                            onClick = { viewModel.setMonitorBaudRate(rate) },
                        )
                    }
                }
                InsetDivider()
                SettingSwitchRow(
                    title = "HEX 发送",
                    summary = "发送十六进制字节，例如 AA 55 01",
                    checked = state.monitor.hexSend,
                    onCheckedChange = viewModel::setMonitorHexSend,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "发送换行",
                    summary = "文本发送时自动追加 CRLF",
                    checked = state.monitor.sendNewline,
                    onCheckedChange = viewModel::setMonitorSendNewline,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "自动滚动",
                    summary = "收到新数据时滚动到串口输出底部",
                    checked = state.monitor.autoScroll,
                    onCheckedChange = viewModel::setMonitorAutoScroll,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "打开时复位设备",
                    summary = "打开串口后发送复位脉冲，让芯片运行固件",
                    checked = state.monitor.resetOnOpen,
                    onCheckedChange = viewModel::setMonitorResetOnOpen,
                )
            }
        }

        item {
            SectionLabel(icon = AppIcon.SPARKLE, text = "外观与体验")
        }
        item {
            GlassCard(padding = PaddingValues(18.dp)) {
                Text(
                    text = "主题",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    options = listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK),
                    selected = state.themeMode,
                    label = { mode ->
                        when (mode) {
                            AppThemeMode.SYSTEM -> "跟随系统"
                            AppThemeMode.LIGHT -> "浅色"
                            AppThemeMode.DARK -> "深色"
                        }
                    },
                    onSelect = viewModel::setThemeMode,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "液态玻璃效果",
                    summary = "半透明玻璃卡片、渐变光晕和悬浮底栏",
                    checked = state.glassEffects,
                    onCheckedChange = viewModel::setGlassEffects,
                )
                InsetDivider()
                SettingSwitchRow(
                    title = "刷写时保持屏幕常亮",
                    summary = "避免刷写过程中屏幕自动熄灭",
                    checked = state.keepScreenOn,
                    onCheckedChange = viewModel::setKeepScreenOn,
                )
            }
        }

        item {
            SectionLabel(icon = AppIcon.DOCUMENT, text = "日志")
        }
        item {
            GlassCard(padding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBadge(
                        icon = AppIcon.DOCUMENT,
                        tint = scheme.primary,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "运行日志",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "共 ${state.logs.size} 条 · 最多保留 200 条",
                            fontSize = 11.sp,
                            color = muted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoftButton(
                        text = "复制全部",
                        icon = AppIcon.COPY,
                        onClick = {
                            copyLogsToClipboard(context, state.logs)
                            Toast.makeText(context, "日志已复制", Toast.LENGTH_SHORT).show()
                        },
                        enabled = state.logs.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        height = 42.dp,
                        containerColor = scheme.primary.copy(alpha = 0.10f),
                        contentColor = scheme.primary,
                    )
                    SoftButton(
                        text = "清空日志",
                        icon = AppIcon.TRASH,
                        onClick = viewModel::clearLogs,
                        enabled = state.logs.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        height = 42.dp,
                        containerColor = AppColors.Rose.copy(alpha = 0.10f),
                        contentColor = AppColors.Rose,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "遇到连接或串口问题时，可复制日志用于排查反馈。",
                    fontSize = 11.sp,
                    color = muted,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                fontSize = 11.5.sp,
                color = scheme.onSurfaceVariantSummary,
                lineHeight = 15.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

private fun copyLogsToClipboard(context: Context, logs: List<LogEntry>) {
    val text = logs.joinToString("\n") { "${it.time} [${it.level}] ${it.message}" }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("ESP Flasher NEXT 日志", text))
}
