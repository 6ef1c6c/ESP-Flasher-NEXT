package com.espflashernext.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.espflashernext.app.firmware.formatByteSize
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SerialTabContent(
    state: FlashUiState,
    viewModel: FlashViewModel,
    innerPadding: PaddingValues,
) {
    val monitor = state.monitor
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var input by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    LaunchedEffect(monitor.text, scrollState.maxValue, monitor.autoScroll) {
        if (monitor.autoScroll) {
            scrollState.scrollTo(Int.MAX_VALUE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .imePadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = if (imeVisible) 10.dp else 110.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SerialConnectionCard(
            state = state,
            viewModel = viewModel,
            compact = imeVisible,
        )
        TerminalPanel(
            monitor = monitor,
            scrollState = scrollState,
            viewModel = viewModel,
            modifier = Modifier.weight(1f),
        )
        SerialSendBar(
            monitor = monitor,
            input = input,
            onInputChange = { input = it },
            onClearInput = { input = "" },
            viewModel = viewModel,
        )
    }
}

@Composable
private fun SerialConnectionCard(
    state: FlashUiState,
    viewModel: FlashViewModel,
    compact: Boolean,
) {
    val monitor = state.monitor
    val device = state.selectedDevice
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val statusColor = when {
        monitor.isOpen -> AppColors.Emerald
        monitor.isOpening || state.permissionPending -> AppColors.Amber
        else -> muted
    }
    val statusText = when {
        monitor.isOpen -> "已连接"
        monitor.isOpening || state.permissionPending -> "打开中"
        else -> "未连接"
    }

    GlassCard(padding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(
                icon = if (monitor.isOpen) AppIcon.TERMINAL else AppIcon.USB,
                tint = if (monitor.isOpen) AppColors.Emerald else scheme.primary,
                size = 40.dp,
                iconSize = 21.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device?.displayName ?: "未选择串口设备",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        monitor.isOpen -> "${device?.driverName ?: "USB 串口"} · ${formatBaud(monitor.baudRate)}"
                        monitor.isOpening -> "正在打开串口…"
                        state.permissionPending -> "等待 USB 授权…"
                        device != null -> "${device.driverName} · ${device.vidPid}"
                        else -> "请先在刷写页选择设备"
                    },
                    fontSize = 11.sp,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(text = statusText, color = statusColor)
        }

        Spacer(Modifier.height(10.dp))

        when {
            monitor.isOpen -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoftButton(
                        text = "关闭串口",
                        icon = AppIcon.STOP,
                        onClick = viewModel::stopMonitorPort,
                        modifier = Modifier.weight(1f),
                        height = 42.dp,
                        containerColor = AppColors.Rose.copy(alpha = 0.11f),
                        contentColor = AppColors.Rose,
                    )
                    SoftButton(
                        text = "复位运行",
                        icon = AppIcon.REFRESH,
                        onClick = viewModel::resetMonitorDevice,
                        modifier = Modifier.weight(1f),
                        height = 42.dp,
                    )
                }
            }

            monitor.isOpening -> {
                SoftButton(
                    text = "取消打开",
                    icon = AppIcon.CLOSE,
                    onClick = viewModel::stopMonitorPort,
                    modifier = Modifier.fillMaxWidth(),
                    height = 42.dp,
                )
            }

            state.permissionPending -> {
                Text(
                    text = "请在系统弹窗中允许访问 USB 设备。",
                    fontSize = 12.5.sp,
                    color = muted,
                )
            }

            device == null -> {
                GradientButton(
                    text = "去刷写页选择设备",
                    icon = AppIcon.USB,
                    onClick = { viewModel.selectTab(AppTab.FLASH) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }

            else -> {
                val hasPermission = device?.hasPermission == true
                GradientButton(
                    text = if (hasPermission) "打开串口" else "授权并打开",
                    icon = AppIcon.TERMINAL,
                    onClick = viewModel::startMonitor,
                    enabled = !state.isFlashing,
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }
        }

        monitor.error?.let { error ->
            Spacer(Modifier.height(10.dp))
            InlineMonitorError(error)
        }

        if (!compact) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SerialBaudRates.forEach { rate ->
                    SelectChip(
                        label = formatBaud(rate),
                        selected = monitor.baudRate == rate,
                        onClick = { viewModel.setMonitorBaudRate(rate) },
                        compact = true,
                    )
                }
            }
            if (!monitor.isOpen && !monitor.isOpening && device != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "打开时独占串口并自动复位设备（可在设置中关闭）。",
                    fontSize = 11.sp,
                    color = muted,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun InlineMonitorError(error: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Rose.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon = AppIcon.WARNING, tint = AppColors.Rose, size = 15.dp, strokeWidth = 2.0.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = error,
            fontSize = 11.sp,
            color = if (LocalIsDarkTheme.current) Color(0xFFFDA4AF) else Color(0xFFBE123C),
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TerminalPanel(
    monitor: SerialMonitorState,
    scrollState: ScrollState,
    viewModel: FlashViewModel,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (monitor.isOpen) AppColors.Emerald else scheme.onSurface.copy(alpha = 0.25f),
                            CircleShape,
                        ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "终端输出",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatByteSize(monitor.receivedBytes),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = muted,
                    modifier = Modifier.weight(1f),
                )
                SelectChip(
                    label = "自动滚动",
                    selected = monitor.autoScroll,
                    onClick = { viewModel.setMonitorAutoScroll(!monitor.autoScroll) },
                    compact = true,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF070D1A))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .verticalScroll(scrollState)
                    .padding(12.dp),
            ) {
                if (monitor.text.isEmpty()) {
                    Column {
                        Text(
                            text = "> 等待串口数据…",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF7DD3FC).copy(alpha = 0.65f),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "打开串口并复位后，芯片日志会显示在这里。",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White.copy(alpha = 0.35f),
                            lineHeight = 16.sp,
                        )
                    }
                } else {
                    SelectionContainer {
                        Text(
                            text = monitor.text,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp,
                            color = Color(0xFFD9F4FF),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SerialSendBar(
    monitor: SerialMonitorState,
    input: String,
    onInputChange: (String) -> Unit,
    onClearInput: () -> Unit,
    viewModel: FlashViewModel,
) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val placeholder = when {
        !monitor.isOpen -> "打开串口后可发送数据"
        monitor.hexSend -> "输入 HEX，如 AA 55 01"
        else -> "输入要发送的数据…"
    }
    GlassCard(padding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp, max = 104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.onSurface.copy(alpha = 0.05f))
                    .border(1.dp, scheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                if (input.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.5.sp,
                        color = muted.copy(alpha = 0.8f),
                        fontFamily = if (monitor.hexSend) FontFamily.Monospace else FontFamily.Default,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    enabled = monitor.isOpen,
                    textStyle = TextStyle(
                        color = scheme.onSurface,
                        fontSize = 13.sp,
                        fontFamily = if (monitor.hexSend) FontFamily.Monospace else FontFamily.Default,
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(10.dp))
            GradientIconButton(
                icon = AppIcon.SEND,
                onClick = { viewModel.sendMonitorText(input) },
                enabled = monitor.isOpen && (input.isNotEmpty() || monitor.sendNewline),
                size = 48.dp,
                iconSize = 20.dp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectChip(
                label = "HEX",
                selected = monitor.hexSend,
                onClick = { viewModel.setMonitorHexSend(!monitor.hexSend) },
                compact = true,
            )
            Spacer(Modifier.width(6.dp))
            SelectChip(
                label = "CRLF",
                selected = monitor.sendNewline,
                onClick = { viewModel.setMonitorSendNewline(!monitor.sendNewline) },
                compact = true,
            )
            Spacer(Modifier.weight(1f))
            TextAction(
                text = "清空",
                onClick = onClearInput,
                enabled = input.isNotEmpty(),
                color = muted,
            )
        }
    }
}
