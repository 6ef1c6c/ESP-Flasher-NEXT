package com.espflashernext.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.espflashernext.app.firmware.FirmwareFile
import com.espflashernext.app.firmware.OffsetParser
import com.espflashernext.app.firmware.formatByteSize
import com.espflashernext.app.usb.UsbDeviceInfo
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun EspFlasherScreen(viewModel: FlashViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.selectedTab != AppTab.FLASH) {
        viewModel.selectTab(AppTab.FLASH)
    }

    EspFlasherTheme(themeMode = state.themeMode) {
        CompositionLocalProvider(LocalGlassEffects provides state.glassEffects) {
            val view = LocalView.current
            val keepScreenOn = state.isFlashing && state.keepScreenOn
            DisposableEffect(keepScreenOn) {
                val window = findActivity(view.context)?.window
                if (keepScreenOn) {
                    window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    if (keepScreenOn) {
                        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }

            val firmwarePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments(),
            ) { uris ->
                viewModel.addFirmware(uris)
            }

            Box(modifier = Modifier.fillMaxSize()) {
                LiquidBackground(modifier = Modifier.fillMaxSize())

                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = { AppTopBar(state.selectedTab, viewModel) },
                ) { innerPadding ->
                    when (state.selectedTab) {
                        AppTab.FLASH -> FlashTabContent(
                            state = state,
                            viewModel = viewModel,
                            innerPadding = innerPadding,
                            onAddFirmware = { firmwarePicker.launch(arrayOf("*/*")) },
                        )

                        AppTab.MONITOR -> SerialTabContent(state, viewModel, innerPadding)
                        AppTab.SETTINGS -> SettingsTabContent(state, viewModel, innerPadding)
                        AppTab.ABOUT -> AboutTabContent(innerPadding)
                    }
                }

                GlassBottomBar(
                    selectedTab = state.selectedTab,
                    onSelect = viewModel::selectTab,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun AppTopBar(tab: AppTab, viewModel: FlashViewModel) {
    val title = when (tab) {
        AppTab.FLASH -> "ESP Flasher NEXT"
        AppTab.MONITOR -> "串口助手"
        AppTab.SETTINGS -> "设置"
        AppTab.ABOUT -> "关于"
    }
    val subtitle = when (tab) {
        AppTab.FLASH -> "USB OTG · 免 root"
        AppTab.MONITOR -> "串口监视与发送"
        AppTab.SETTINGS -> "刷写与串口偏好"
        AppTab.ABOUT -> "版本、许可证与反馈"
    }
    SmallTopAppBar(
        title = title,
        subtitle = subtitle,
        color = Color.Transparent,
        actions = {
            when (tab) {
                AppTab.FLASH -> TextButton(text = "扫描", onClick = viewModel::refreshDevices)
                AppTab.MONITOR -> TextButton(text = "清空", onClick = viewModel::clearMonitorText)
                else -> Unit
            }
        },
    )
}

@Composable
private fun FlashTabContent(
    state: FlashUiState,
    viewModel: FlashViewModel,
    innerPadding: PaddingValues,
    onAddFirmware: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DeviceCard(
                state = state,
                onRefresh = viewModel::refreshDevices,
                onConnect = viewModel::connect,
                onRequestPermission = viewModel::requestPermission,
                onDisconnect = viewModel::disconnect,
                onSelectDevice = viewModel::selectDevice,
            )
        }

        state.chip?.let { chip ->
            item {
                ChipCard(
                    chip = chip,
                    enabled = !state.isFlashing,
                    onReboot = viewModel::rebootDevice,
                )
            }
        }

        item {
            FirmwareCard(
                firmware = state.firmware,
                enabled = !state.isFlashing,
                onAdd = onAddFirmware,
                onRemove = viewModel::removeFirmware,
                onOffsetChange = viewModel::updateOffset,
                onClear = viewModel::clearFirmware,
            )
        }

        item {
            OptionsCard(
                baudRate = state.baudRate,
                verify = state.verify,
                autoReset = state.autoReset,
                enabled = !state.isFlashing,
                onBaudRateChange = viewModel::setBaudRate,
                onVerifyChange = viewModel::setVerify,
                onAutoResetChange = viewModel::setAutoReset,
            )
        }

        item {
            ActionCard(
                state = state,
                onFlash = viewModel::startFlash,
                onCancel = viewModel::cancelFlash,
                onDismissError = viewModel::clearError,
            )
        }

        item {
            LogCard(
                logs = state.logs,
                onClear = viewModel::clearLogs,
            )
        }
    }
}

@Composable
private fun DeviceCard(
    state: FlashUiState,
    onRefresh: () -> Unit,
    onConnect: (UsbDeviceInfo) -> Unit,
    onRequestPermission: (UsbDeviceInfo) -> Unit,
    onDisconnect: () -> Unit,
    onSelectDevice: (UsbDeviceInfo) -> Unit,
) {
    val device = state.selectedDevice
    var showDeviceList by remember { mutableStateOf(false) }
    val statusText = when {
        state.permissionPending -> "等待 USB 授权"
        state.status == ConnectionStatus.CONNECTING -> "正在连接…"
        state.status == ConnectionStatus.CONNECTED -> "已连接"
        else -> "未连接"
    }
    val statusColors = statusPalette(state.status, state.permissionPending)

    GlassCard(insideMargin = PaddingValues(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiuixTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "USB",
                    color = MiuixTheme.colorScheme.onPrimaryContainer,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "USB 设备",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = statusText,
                    fontSize = 13.sp,
                    color = statusColors.second,
                )
            }
            StatusPill(statusText, statusColors.first, statusColors.second)
        }

        Spacer(Modifier.height(14.dp))

        if (device == null) {
            Text(
                text = "请使用 USB OTG 转接头连接 ESP32 开发板。",
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "支持 CDC-ACM、CH340、CP210x、FTDI、PL2303 等常见串口芯片。",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRefresh) {
                Text("重新扫描")
            }
        } else {
            Text(
                text = device.displayName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${device.driverName} · ${device.vidPid}",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))

            when {
                state.status == ConnectionStatus.CONNECTED -> {
                    TextButton(
                        text = "断开连接",
                        onClick = onDisconnect,
                    )
                }

                state.status == ConnectionStatus.CONNECTING -> {
                    Column {
                        Text(
                            text = "正在同步芯片，请稍候…",
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(text = "取消连接", onClick = onDisconnect)
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            if (device.hasPermission) onConnect(device) else onRequestPermission(device)
                        },
                        enabled = !state.permissionPending,
                    ) {
                        Text(if (device.hasPermission) "连接设备" else "授权并连接")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "若没有自动复位电路：按住 BOOT，点按 RESET，再松开 BOOT 后连接。",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (state.devices.size > 1) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    text = if (showDeviceList) {
                        "收起设备列表"
                    } else {
                        "切换设备（${state.devices.size}）"
                    },
                    onClick = { showDeviceList = !showDeviceList },
                )
                if (showDeviceList) {
                    state.devices.forEach { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    showDeviceList = false
                                    onSelectDevice(candidate)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.displayName,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${candidate.driverName} · ${candidate.vidPid}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            if (candidate.id == state.selectedDevice?.id) {
                                Text(
                                    text = "当前",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipCard(
    chip: ChipDetails,
    enabled: Boolean,
    onReboot: () -> Unit,
) {
    GlassCard(insideMargin = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "已识别的芯片",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = "就绪",
                background = MiuixTheme.colorScheme.primaryContainer,
                foreground = MiuixTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = chip.name,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${chip.transportName} · Chip ID ${chip.chipId} · ${chip.baudRate / 1000} kbps",
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (chip.name == "ESP8266") {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ESP8266 启动日志通常为 74880；该芯片 ROM 不支持 MD5，校验会自动跳过。",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(text = "重启设备", onClick = onReboot, enabled = enabled)
    }
}

@Composable
private fun FirmwareCard(
    firmware: List<FirmwareFile>,
    enabled: Boolean,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onOffsetChange: (String, Long) -> Unit,
    onClear: () -> Unit,
) {
    GlassCard(insideMargin = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "固件",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (firmware.isNotEmpty()) {
                    Text(
                        text = "${firmware.size} 个文件 · ${formatByteSize(firmware.sumOf { it.size.toLong() })}",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            TextButton(text = "添加", onClick = onAdd, enabled = enabled)
        }

        if (firmware.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "选择要写入的 .bin 文件，添加后请手动填写刷写偏移。",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAdd, enabled = enabled) {
                Text("选择固件文件")
            }
        } else {
            firmware.forEachIndexed { index, file ->
                if (index > 0) SectionDivider()
                FirmwareRow(
                    file = file,
                    enabled = enabled,
                    onRemove = { onRemove(file.id) },
                    onOffsetChange = { onOffsetChange(file.id, it) },
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(text = "继续添加", onClick = onAdd, enabled = enabled)
                Spacer(Modifier.weight(1f))
                TextButton(text = "清空", onClick = onClear, enabled = enabled)
            }
        }
    }
}

@Composable
private fun FirmwareRow(
    file: FirmwareFile,
    enabled: Boolean,
    onRemove: () -> Unit,
    onOffsetChange: (Long) -> Unit,
) {
    var offsetText by remember(file.id, file.offset) {
        mutableStateOf(OffsetParser.format(file.offset))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatByteSize(file.size.toLong()),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        Spacer(Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "偏移 (hex)",
                fontSize = 10.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(3.dp))
            BasicTextField(
                value = offsetText,
                onValueChange = { newText ->
                    if (enabled && newText.isHexOffsetInput()) {
                        offsetText = newText
                        OffsetParser.parse(newText)?.let(onOffsetChange)
                    }
                },
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                modifier = Modifier
                    .width(98.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MiuixTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 9.dp, vertical = 7.dp),
            )
        }

        Spacer(Modifier.width(4.dp))
        TextButton(text = "移除", onClick = onRemove, enabled = enabled)
    }
}

@Composable
private fun OptionsCard(
    baudRate: Int,
    verify: Boolean,
    autoReset: Boolean,
    enabled: Boolean,
    onBaudRateChange: (Int) -> Unit,
    onVerifyChange: (Boolean) -> Unit,
    onAutoResetChange: (Boolean) -> Unit,
) {
    GlassCard(insideMargin = PaddingValues(16.dp)) {
        Text(
            text = "刷写设置",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "串口速度",
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(115_200, 230_400, 460_800, 921_600).forEach { rate ->
                BaudChip(
                    label = "${rate / 1000}k",
                    selected = baudRate == rate,
                    enabled = enabled,
                    onClick = { onBaudRateChange(rate) },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MD5 校验",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "写入完成后由芯片计算 Flash 区域的 MD5 并比对。",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = verify,
                onCheckedChange = onVerifyChange,
                enabled = enabled,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "自动复位",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "连接时通过 DTR/RTS 进入下载模式；关闭后需要手动按住 BOOT 再复位。",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = autoReset,
                onCheckedChange = onAutoResetChange,
                enabled = enabled,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (autoReset) {
                "当前使用 ROM 下载模式，未上传 stub。速度受串口稳定性限制，921600 需要质量较好的 USB 转串口。"
            } else {
                "自动复位已关闭。连接前请手动进入下载模式：按住 BOOT，点按 RESET，再松开 BOOT。"
            },
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun ActionCard(
    state: FlashUiState,
    onFlash: () -> Unit,
    onCancel: () -> Unit,
    onDismissError: () -> Unit,
) {
    GlassCard(insideMargin = PaddingValues(16.dp)) {
        state.error?.let { error ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiuixTheme.colorScheme.errorContainer)
                    .padding(14.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "操作失败",
                            color = MiuixTheme.colorScheme.onErrorContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(text = "关闭", onClick = onDismissError)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = error,
                        color = MiuixTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Button(
            onClick = { if (state.isFlashing) onCancel() else onFlash() },
            enabled = state.isFlashing || state.canFlash,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(
                text = when {
                    state.isFlashing -> "取消刷写"
                    state.firmware.isEmpty() -> "请先添加固件"
                    !state.isConnected -> "请先连接设备"
                    else -> "开始刷写"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (state.isFlashing) {
            Spacer(Modifier.height(14.dp))
            val progress = state.progress
            LinearProgressIndicator(
                progress = progress?.percent,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = progress?.stage ?: "准备中…",
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${((progress?.percent ?: 0f) * 100f).toInt()}%",
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            progress?.detail?.takeIf { it.isNotEmpty() }?.let {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = it,
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else if (!state.isConnected || state.firmware.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "连接设备并添加至少一个固件后，刷写按钮才会启用。",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LogCard(
    logs: List<LogEntry>,
    onClear: () -> Unit,
) {
    GlassCard(insideMargin = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "日志",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(text = "清空", onClick = onClear)
        }
        Spacer(Modifier.height(8.dp))

        if (logs.isEmpty()) {
            Text(
                text = "等待操作…",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        } else {
            logs.takeLast(40).forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                ) {
                    Text(
                        text = entry.time,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = entry.message,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = when (entry.level) {
                            LogLevel.SUCCESS -> MiuixTheme.colorScheme.primary
                            LogLevel.WARN -> MiuixTheme.colorScheme.secondary
                            LogLevel.ERROR -> MiuixTheme.colorScheme.error
                            LogLevel.INFO -> MiuixTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BaudChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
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
            .background(if (enabled) background else background.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (enabled) foreground else foreground.copy(alpha = 0.5f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun StatusPill(
    text: String,
    background: Color,
    foreground: Color,
) {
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
private fun statusPalette(
    status: ConnectionStatus,
    permissionPending: Boolean,
): Pair<Color, Color> {
    return when {
        permissionPending -> MiuixTheme.colorScheme.secondaryContainer to
            MiuixTheme.colorScheme.onSecondaryContainer

        status == ConnectionStatus.CONNECTED -> MiuixTheme.colorScheme.primaryContainer to
            MiuixTheme.colorScheme.onPrimaryContainer

        status == ConnectionStatus.CONNECTING -> MiuixTheme.colorScheme.secondaryContainer to
            MiuixTheme.colorScheme.onSecondaryContainer

        else -> MiuixTheme.colorScheme.surfaceVariant to
            MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
}

@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.dividerLine),
    )
}

private fun String.isHexOffsetInput(): Boolean =
    length <= 10 && all {
        it.isDigit() || it.lowercaseChar() in 'a'..'f' || it == 'x' || it == 'X' || it == '_'
    }

private fun findActivity(context: Context): Activity? {
    var current: Context? = context
    while (current != null) {
        if (current is Activity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}
