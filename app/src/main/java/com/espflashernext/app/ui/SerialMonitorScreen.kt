package com.espflashernext.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SerialMonitorScreen(
    viewModel: FlashViewModel,
    state: FlashUiState,
) {
    val monitor = state.monitor
    var input by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    BackHandler {
        viewModel.closeMonitor()
    }

    LaunchedEffect(monitor.text, scrollState.maxValue, monitor.autoScroll) {
        if (monitor.autoScroll) {
            scrollState.scrollTo(Int.MAX_VALUE)
        }
    }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "串口助手",
                subtitle = "监视与发送串口数据",
                navigationIcon = {
                    TextButton(text = "返回", onClick = viewModel::closeMonitor)
                },
                actions = {
                    TextButton(text = "清空", onClick = viewModel::clearMonitorText)
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                MonitorDeviceCard(state, viewModel)
            }
            item {
                MonitorSettingsCard(monitor, viewModel)
            }
            item {
                MonitorOutputCard(monitor, scrollState)
            }
            item {
                MonitorSendCard(
                    monitor = monitor,
                    input = input,
                    onInputChange = { input = it },
                    onSend = { viewModel.sendMonitorText(input) },
                    onClearInput = { input = "" },
                )
            }
        }
    }
}

@Composable
private fun MonitorDeviceCard(
    state: FlashUiState,
    viewModel: FlashViewModel,
) {
    val monitor = state.monitor
    val device = state.selectedDevice

    Card(insideMargin = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "串口设备",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = device?.displayName ?: "未选择设备",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            MonitorStatusPill(monitor)
        }

        device?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${it.driverName} · ${it.vidPid}",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        monitor.error?.let { error ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = error,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                monitor.isOpen -> {
                    TextButton(text = "关闭串口", onClick = viewModel::stopMonitorPort)
                    TextButton(text = "复位", onClick = viewModel::resetMonitorDevice)
                }

                monitor.isOpening || state.permissionPending -> {
                    Text(
                        text = if (state.permissionPending) {
                            "等待 USB 授权…"
                        } else {
                            "正在打开串口…"
                        },
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                else -> {
                    Button(
                        onClick = viewModel::startMonitor,
                        enabled = device != null && !state.isFlashing,
                    ) {
                        Text(if (device?.hasPermission == true) "打开串口" else "授权并打开")
                    }
                }
            }

            if (device == null) {
                TextButton(text = "返回主页", onClick = viewModel::closeMonitor)
            }
        }

        if (!monitor.isOpen && !monitor.isOpening) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "串口助手会独占 USB 串口；打开时会先断开当前的刷写连接。",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun MonitorSettingsCard(
    monitor: SerialMonitorState,
    viewModel: FlashViewModel,
) {
    Card(insideMargin = PaddingValues(16.dp)) {
        Text(
            text = "串口设置",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "波特率",
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(115_200, 460_800, 921_600).forEach { rate ->
                MonitorBaudChip(
                    label = "${rate / 1000}k",
                    selected = monitor.baudRate == rate,
                    onClick = { viewModel.setMonitorBaudRate(rate) },
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        MonitorSwitchRow(
            title = "HEX 发送",
            summary = "输入十六进制字节，例如 AA 55 01",
            checked = monitor.hexSend,
            onCheckedChange = viewModel::setMonitorHexSend,
        )
        MonitorSwitchRow(
            title = "发送换行",
            summary = "发送时自动追加 CRLF",
            checked = monitor.sendNewline,
            onCheckedChange = viewModel::setMonitorSendNewline,
        )
        MonitorSwitchRow(
            title = "自动滚动",
            summary = "接收新数据时滚动到底部",
            checked = monitor.autoScroll,
            onCheckedChange = viewModel::setMonitorAutoScroll,
        )
    }
}

@Composable
private fun MonitorSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = summary,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MonitorOutputCard(
    monitor: SerialMonitorState,
    scrollState: ScrollState,
) {
    Card(insideMargin = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "接收数据",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${monitor.text.length} 字符",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MiuixTheme.colorScheme.surfaceVariant)
                .verticalScroll(scrollState)
                .padding(12.dp),
        ) {
            if (monitor.text.isEmpty()) {
                Text(
                    text = "等待串口数据…",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                SelectionContainer {
                    Text(
                        text = monitor.text,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitorSendCard(
    monitor: SerialMonitorState,
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onClearInput: () -> Unit,
) {
    Card(insideMargin = PaddingValues(16.dp)) {
        Text(
            text = "发送数据",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = input,
            onValueChange = onInputChange,
            enabled = monitor.isOpen,
            textStyle = TextStyle(
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
            ),
            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MiuixTheme.colorScheme.surfaceVariant)
                .padding(10.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                text = "清空输入",
                onClick = onClearInput,
                enabled = input.isNotEmpty(),
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onSend,
                enabled = monitor.isOpen && (input.isNotEmpty() || monitor.sendNewline),
            ) {
                Text("发送")
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                !monitor.isOpen -> "打开串口后可发送数据。"
                monitor.hexSend -> "HEX 模式：输入字节，例如 AA 55 01；非法字符会提示错误。"
                else -> "文本按 UTF-8 发送；可在上方开启“发送换行”。"
            },
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun MonitorStatusPill(monitor: SerialMonitorState) {
    val text = when {
        monitor.isOpen -> "已打开"
        monitor.isOpening -> "打开中"
        else -> "未打开"
    }
    val background = when {
        monitor.isOpen -> MiuixTheme.colorScheme.primaryContainer
        monitor.isOpening -> MiuixTheme.colorScheme.secondaryContainer
        else -> MiuixTheme.colorScheme.surfaceVariant
    }
    val foreground = when {
        monitor.isOpen -> MiuixTheme.colorScheme.onPrimaryContainer
        monitor.isOpening -> MiuixTheme.colorScheme.onSecondaryContainer
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = foreground,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MonitorBaudChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.surfaceVariant
    }
    val foreground = if (selected) {
        MiuixTheme.colorScheme.onPrimary
    } else {
        MiuixTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = foreground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
