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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.espflashernext.app.firmware.FirmwareFile
import com.espflashernext.app.firmware.OffsetParser
import com.espflashernext.app.firmware.formatByteSize
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun FlashTabContent(
    state: FlashUiState,
    viewModel: FlashViewModel,
    innerPadding: PaddingValues,
    onAddFirmware: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ConnectionHero(state = state, viewModel = viewModel)
        }
        item {
            FirmwareSection(
                firmware = state.firmware,
                enabled = !state.isFlashing,
                onAdd = onAddFirmware,
                onRemove = viewModel::removeFirmware,
                onOffsetChange = viewModel::updateOffset,
                onClear = viewModel::clearFirmware,
            )
        }
        item {
            FlashOptionsSection(state = state, viewModel = viewModel)
        }
        item {
            FlashActionSection(state = state, viewModel = viewModel)
        }
        item {
            RecentLogSection(logs = state.logs, onClear = viewModel::clearLogs)
        }
    }
}

@Composable
private fun ConnectionHero(state: FlashUiState, viewModel: FlashViewModel) {
    val device = state.selectedDevice
    val chip = state.chip
    val connected = state.status == ConnectionStatus.CONNECTED
    val connecting = state.status == ConnectionStatus.CONNECTING
    val pending = state.permissionPending
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val neutral = scheme.onSurfaceVariantSummary
    val statusColor = when {
        connected -> AppColors.Emerald
        connecting || pending -> AppColors.Amber
        else -> neutral
    }
    val statusText = when {
        pending -> "等待授权"
        connecting -> "连接中"
        connected -> "已连接"
        else -> "未连接"
    }
    var devicesExpanded by remember { mutableStateOf(false) }

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = if (connected) AppIcon.CHIP else AppIcon.USB,
                tint = if (connected) AppColors.Emerald else scheme.primary,
                size = 48.dp,
                iconSize = 25.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        connected && chip != null -> chip.name
                        device != null -> device.displayName
                        else -> "等待连接设备"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        connected && chip != null -> "${chip.transportName} · ${formatBaud(chip.baudRate)}"
                        device != null -> "${device.driverName} · ${device.vidPid}"
                        else -> "通过 USB OTG 连接 ESP32 / ESP8266"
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

        Spacer(Modifier.height(14.dp))

        when {
            device == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.primary.copy(alpha = 0.06f))
                        .dashedRoundBorder(scheme.primary.copy(alpha = 0.30f), radius = 16.dp)
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(icon = AppIcon.USB, tint = scheme.primary, size = 19.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "未发现 USB 设备",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "请确认 OTG 转接头与数据线已连接，然后重新扫描。",
                                fontSize = 11.sp,
                                color = muted,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = "重新扫描设备",
                    icon = AppIcon.REFRESH,
                    onClick = viewModel::refreshDevices,
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                )
            }

            connected -> {
                val activeChip = chip
                if (activeChip != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetaTile(
                            label = "Chip ID",
                            value = if (activeChip.chipId >= 0) activeChip.chipId.toString() else "—",
                            modifier = Modifier.weight(1f),
                        )
                        MetaTile(
                            label = "连接速率",
                            value = formatBaud(activeChip.baudRate),
                            modifier = Modifier.weight(1f),
                        )
                        MetaTile(
                            label = "校验",
                            value = when {
                                activeChip.name == "ESP8266" -> "跳过"
                                state.verify -> "MD5"
                                else -> "关闭"
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (activeChip.name == "ESP8266") {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppColors.Cyan.copy(alpha = 0.10f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(icon = AppIcon.INFO, tint = AppColors.Cyan, size = 16.dp, strokeWidth = 2.0.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ESP8266 启动日志通常为 74880；ROM 不支持 MD5，将自动跳过校验。",
                                fontSize = 11.sp,
                                color = scheme.onSurface,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoftButton(
                        text = "重启设备",
                        icon = AppIcon.REFRESH,
                        onClick = viewModel::rebootDevice,
                        enabled = !state.isFlashing,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                    )
                    SoftButton(
                        text = "断开连接",
                        icon = AppIcon.CLOSE,
                        onClick = viewModel::disconnect,
                        enabled = !state.isFlashing,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        containerColor = AppColors.Rose.copy(alpha = 0.10f),
                        contentColor = AppColors.Rose,
                    )
                }
            }

            connecting -> {
                Text(
                    text = "正在同步芯片，请稍候…",
                    fontSize = 12.5.sp,
                    color = muted,
                )
                Spacer(Modifier.height(10.dp))
                SoftButton(
                    text = "取消连接",
                    icon = AppIcon.CLOSE,
                    onClick = viewModel::disconnect,
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }

            pending -> {
                Text(
                    text = "请在系统弹窗中允许访问该 USB 设备。",
                    fontSize = 12.5.sp,
                    color = muted,
                )
            }

            else -> {
                val hasPermission = device?.hasPermission == true
                GradientButton(
                    text = if (hasPermission) "连接设备" else "授权并连接",
                    icon = AppIcon.BOLT,
                    onClick = {
                        if (device != null) {
                            if (hasPermission) viewModel.connect(device) else viewModel.requestPermission(device)
                        }
                    },
                    enabled = !state.isFlashing,
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "若无法自动进入下载模式：按住 BOOT 不放，点按 RESET，再松开 BOOT 后重试。",
                    fontSize = 11.sp,
                    color = muted,
                    lineHeight = 15.sp,
                )
            }
        }

        if (device != null && state.devices.size > 1) {
            val currentDevice = device
            Spacer(Modifier.height(10.dp))
            SoftButton(
                text = if (devicesExpanded) "收起设备列表" else "切换设备 · 共 ${state.devices.size} 个",
                icon = AppIcon.USB,
                onClick = { devicesExpanded = !devicesExpanded },
                enabled = !state.isFlashing && !pending,
                modifier = Modifier.fillMaxWidth(),
                height = 38.dp,
                containerColor = scheme.onSurface.copy(alpha = 0.045f),
                contentColor = muted,
            )
            if (devicesExpanded) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.onSurface.copy(alpha = 0.035f))
                        .padding(4.dp),
                ) {
                    state.devices.forEach { candidate ->
                        val selected = candidate.id == currentDevice.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                                )
                                .clickable(enabled = !state.isFlashing && !pending) {
                                    devicesExpanded = false
                                    viewModel.selectDevice(candidate)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(
                                icon = if (selected) AppIcon.CHECK else AppIcon.USB,
                                tint = if (selected) scheme.primary else muted,
                                size = 17.dp,
                                strokeWidth = 2.0.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${candidate.driverName} · ${candidate.vidPid}",
                                    fontSize = 10.5.sp,
                                    color = muted,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
private fun MetaTile(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MiuixTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.onSurface.copy(alpha = 0.045f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = scheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FirmwareSection(
    firmware: List<FirmwareFile>,
    enabled: Boolean,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onOffsetChange: (String, Long) -> Unit,
    onClear: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val total = firmware.sumOf { it.size.toLong() }
    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(
                icon = AppIcon.FOLDER,
                tint = AppColors.Violet,
                size = 40.dp,
                iconSize = 20.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "固件文件",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = if (firmware.isEmpty()) "尚未添加" else "${firmware.size} 个文件 · ${formatByteSize(total)}",
                    fontSize = 11.sp,
                    color = muted,
                )
            }
            if (firmware.isNotEmpty()) {
                TextAction(
                    text = "清空",
                    onClick = onClear,
                    enabled = enabled,
                    color = AppColors.Rose,
                    icon = AppIcon.TRASH,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        if (firmware.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(scheme.primary.copy(alpha = 0.05f))
                    .dashedRoundBorder(scheme.primary.copy(alpha = 0.34f), radius = 18.dp)
                    .clickable(enabled = enabled, onClick = onAdd)
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconBadge(
                        icon = AppIcon.FOLDER,
                        tint = scheme.primary,
                        size = 46.dp,
                        iconSize = 23.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "选择固件文件",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "支持 .bin，可同时添加 bootloader、分区表和应用固件",
                        fontSize = 11.sp,
                        color = muted,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp,
                    )
                }
            }
        } else {
            firmware.forEachIndexed { index, file ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                FirmwareRow(
                    file = file,
                    enabled = enabled,
                    onRemove = { onRemove(file.id) },
                    onOffsetChange = { onOffsetChange(file.id, it) },
                )
            }
            Spacer(Modifier.height(12.dp))
            SoftButton(
                text = "继续添加固件",
                icon = AppIcon.PLUS,
                onClick = onAdd,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                height = 42.dp,
                containerColor = scheme.primary.copy(alpha = 0.09f),
                contentColor = scheme.primary,
            )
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
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    var offsetText by remember(file.id, file.offset) {
        mutableStateOf(OffsetParser.format(file.offset))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.onSurface.copy(alpha = 0.04f))
            .border(0.8.dp, scheme.onSurface.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = AppIcon.DOCUMENT,
            tint = AppColors.Violet,
            size = 34.dp,
            iconSize = 17.dp,
            corner = 11.dp,
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatByteSize(file.size.toLong()),
                    fontSize = 10.sp,
                    color = muted,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                Text(text = "·", fontSize = 10.sp, color = muted)
                Spacer(Modifier.width(4.dp))
                Text(text = "偏移", fontSize = 10.sp, color = muted, maxLines = 1)
                Spacer(Modifier.width(3.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(scheme.primary.copy(alpha = 0.08f))
                        .border(0.8.dp, scheme.primary.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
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
                            color = if (enabled) scheme.onSurface else muted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier
                            .width(62.dp)
                            .padding(vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) AppColors.Rose.copy(alpha = 0.10f) else scheme.onSurface.copy(alpha = 0.04f),
                )
                .clickable(enabled = enabled, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(
                icon = AppIcon.CLOSE,
                tint = AppColors.Rose.copy(alpha = if (enabled) 0.9f else 0.35f),
                size = 13.dp,
                strokeWidth = 2.0.dp,
            )
        }
    }
}

@Composable
private fun FlashOptionsSection(state: FlashUiState, viewModel: FlashViewModel) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val enabled = !state.isFlashing
    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(
                icon = AppIcon.SLIDERS,
                tint = scheme.primary,
                size = 38.dp,
                iconSize = 20.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "刷写参数",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = "波特率、校验与复位方式",
                    fontSize = 11.sp,
                    color = muted,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SegmentedControl(
            options = FlashBaudRates,
            selected = state.baudRate,
            label = { formatBaud(it) },
            onSelect = viewModel::setBaudRate,
            enabled = enabled,
        )
        Spacer(Modifier.height(14.dp))
        CompactSwitchRow(
            title = "MD5 校验",
            summary = "写入后由芯片计算并比对 Flash 内容的 MD5",
            checked = state.verify,
            enabled = enabled,
            onCheckedChange = viewModel::setVerify,
        )
        Spacer(Modifier.height(12.dp))
        CompactSwitchRow(
            title = "自动复位",
            summary = "连接时通过 DTR/RTS 自动进入下载模式",
            checked = state.autoReset,
            enabled = enabled,
            onCheckedChange = viewModel::setAutoReset,
        )
    }
}

@Composable
private fun CompactSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = summary,
                fontSize = 11.sp,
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

@Composable
private fun FlashActionSection(state: FlashUiState, viewModel: FlashViewModel) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    if (state.isFlashing) {
        val progress = state.progress
        val percent = (progress?.percent ?: 0f).coerceIn(0f, 1f)
        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(
                    icon = AppIcon.BOLT,
                    tint = AppColors.Cyan,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "正在刷写",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = progress?.stage ?: "准备中…",
                        fontSize = 11.5.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(percent * 100).toInt()}%",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = scheme.primary,
                )
            }
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = progress?.percent,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = progress?.detail?.takeIf { it.isNotEmpty() } ?: "保持连接，勿断开电源",
                fontSize = 11.sp,
                color = muted,
            )
            Spacer(Modifier.height(14.dp))
            SoftButton(
                text = "取消刷写",
                icon = AppIcon.STOP,
                onClick = viewModel::cancelFlash,
                modifier = Modifier.fillMaxWidth(),
                height = 44.dp,
                containerColor = AppColors.Rose.copy(alpha = 0.12f),
                contentColor = AppColors.Rose,
            )
        }
    } else {
        val total = state.firmware.sumOf { it.size.toLong() }
        GlassCard(padding = PaddingValues(18.dp)) {
            GradientButton(
                text = when {
                    state.firmware.isEmpty() && !state.isConnected -> "连接设备并添加固件"
                    state.firmware.isEmpty() -> "请先添加固件"
                    !state.isConnected -> "请先连接设备"
                    else -> "开始刷写"
                },
                icon = AppIcon.BOLT,
                onClick = viewModel::startFlash,
                enabled = state.canFlash,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (state.canFlash) {
                    "将写入 ${state.firmware.size} 个文件 · ${formatByteSize(total)} · ${formatBaud(state.baudRate)}"
                } else {
                    "连接设备并添加至少一个固件后即可开始刷写。"
                },
                fontSize = 11.5.sp,
                color = muted,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun RecentLogSection(logs: List<LogEntry>, onClear: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    var expanded by remember { mutableStateOf(false) }
    val visibleLogs = if (expanded) logs.takeLast(40) else logs.takeLast(4)
    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(
                icon = AppIcon.DOCUMENT,
                tint = scheme.primary,
                size = 36.dp,
                iconSize = 18.dp,
                corner = 12.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "运行日志",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = if (logs.isEmpty()) "暂无日志" else "共 ${logs.size} 条记录",
                    fontSize = 11.sp,
                    color = muted,
                )
            }
            if (logs.isNotEmpty()) {
                TextAction(
                    text = "清空",
                    onClick = onClear,
                    color = AppColors.Rose,
                    icon = AppIcon.TRASH,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (logs.isEmpty()) {
            Text(
                text = "连接设备或添加固件后，操作记录会显示在这里。",
                fontSize = 11.5.sp,
                color = muted,
                lineHeight = 16.sp,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.onSurface.copy(alpha = 0.04f))
                    .padding(12.dp),
            ) {
                visibleLogs.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(Modifier.height(7.dp))
                    LogLine(entry)
                }
            }
            if (logs.size > 4) {
                Spacer(Modifier.height(6.dp))
                TextAction(
                    text = if (expanded) "收起日志" else "展开全部 ${logs.size} 条",
                    onClick = { expanded = !expanded },
                    icon = if (expanded) null else AppIcon.CHEVRON_DOWN,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun LogLine(entry: LogEntry) {
    val scheme = MiuixTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val dotColor = when (entry.level) {
        LogLevel.SUCCESS -> AppColors.Emerald
        LogLevel.WARN -> AppColors.Amber
        LogLevel.ERROR -> AppColors.Rose
        LogLevel.INFO -> AppColors.Slate
    }
    val messageColor = when (entry.level) {
        LogLevel.ERROR -> if (LocalIsDarkTheme.current) Color(0xFFFDA4AF) else Color(0xFFBE123C)
        LogLevel.WARN -> if (LocalIsDarkTheme.current) Color(0xFFFCD34D) else Color(0xFFB45309)
        else -> scheme.onSurface
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(6.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = entry.time,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = muted,
            modifier = Modifier.width(50.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = entry.message,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = messageColor,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun String.isHexOffsetInput(): Boolean =
    length <= 10 && all {
        it.isDigit() || it.lowercaseChar() in 'a'..'f' || it == 'x' || it == 'X' || it == '_'
    }
