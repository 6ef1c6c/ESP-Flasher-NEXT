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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsTabContent(
    state: FlashUiState,
    viewModel: FlashViewModel,
    innerPadding: PaddingValues,
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { GlassSectionTitle("刷写") }
        item {
            GlassCard {
                Text("默认串口速度", fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(115_200, 230_400, 460_800, 921_600).forEach { rate ->
                        GlassChoiceChip(
                            label = "${rate / 1000}k",
                            selected = state.baudRate == rate,
                            onClick = { viewModel.setBaudRate(rate) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "MD5 校验",
                    summary = "刷写完成后由芯片计算并核对 MD5",
                    checked = state.verify,
                    enabled = !state.isFlashing,
                    onCheckedChange = viewModel::setVerify,
                )
                SettingSwitchRow(
                    title = "自动复位",
                    summary = "连接时通过 DTR/RTS 进入下载模式",
                    checked = state.autoReset,
                    enabled = !state.isFlashing,
                    onCheckedChange = viewModel::setAutoReset,
                )
            }
        }

        item { GlassSectionTitle("串口") }
        item {
            GlassCard {
                Text("默认波特率", fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(9_600, 74_880, 115_200, 230_400, 460_800, 921_600).forEach { rate ->
                        GlassChoiceChip(
                            label = if (rate == 74_880) "74.88k" else "${rate / 1000}k",
                            selected = state.monitor.baudRate == rate,
                            onClick = { viewModel.setMonitorBaudRate(rate) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "HEX 发送",
                    summary = "发送十六进制字节，例如 AA 55 01",
                    checked = state.monitor.hexSend,
                    onCheckedChange = viewModel::setMonitorHexSend,
                )
                SettingSwitchRow(
                    title = "发送换行",
                    summary = "文本发送时自动追加 CRLF",
                    checked = state.monitor.sendNewline,
                    onCheckedChange = viewModel::setMonitorSendNewline,
                )
                SettingSwitchRow(
                    title = "自动滚动",
                    summary = "收到新数据时滚动到串口输出底部",
                    checked = state.monitor.autoScroll,
                    onCheckedChange = viewModel::setMonitorAutoScroll,
                )
                SettingSwitchRow(
                    title = "打开时复位设备",
                    summary = "打开串口后发送复位脉冲，让芯片运行固件而不是停在下载模式",
                    checked = state.monitor.resetOnOpen,
                    onCheckedChange = viewModel::setMonitorResetOnOpen,
                )
            }
        }

        item { GlassSectionTitle("日志") }
        item {
            GlassCard {
                Text("运行日志", fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "共 ${state.logs.size} 条，最多保留 200 条。遇到连接问题时请复制日志并反馈。",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = "复制全部",
                        enabled = state.logs.isNotEmpty(),
                        onClick = {
                            copyLogsToClipboard(context, state.logs)
                            Toast.makeText(context, "日志已复制", Toast.LENGTH_SHORT).show()
                        },
                    )
                    TextButton(
                        text = "清空日志",
                        enabled = state.logs.isNotEmpty(),
                        onClick = viewModel::clearLogs,
                    )
                }
            }
        }

        item { GlassSectionTitle("外观与体验") }
        item {
            GlassCard {
                Text("主题", fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChoiceChip(
                        label = "跟随系统",
                        selected = state.themeMode == AppThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(AppThemeMode.SYSTEM) },
                    )
                    GlassChoiceChip(
                        label = "浅色",
                        selected = state.themeMode == AppThemeMode.LIGHT,
                        onClick = { viewModel.setThemeMode(AppThemeMode.LIGHT) },
                    )
                    GlassChoiceChip(
                        label = "深色",
                        selected = state.themeMode == AppThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(AppThemeMode.DARK) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "液态玻璃效果",
                    summary = "半透明卡片、模糊背景和悬浮底栏",
                    checked = state.glassEffects,
                    onCheckedChange = viewModel::setGlassEffects,
                )
                SettingSwitchRow(
                    title = "刷写时保持屏幕常亮",
                    summary = "避免刷写过程中屏幕自动熄灭",
                    checked = state.keepScreenOn,
                    onCheckedChange = viewModel::setKeepScreenOn,
                )
            }
        }
    }
}

private fun copyLogsToClipboard(context: Context, logs: List<LogEntry>) {
    val text = logs.joinToString("\n") { "${it.time} [${it.level}] ${it.message}" }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("ESP Flasher NEXT 日志", text))
}

@Composable
private fun SettingSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp)
            Text(
                text = summary,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
