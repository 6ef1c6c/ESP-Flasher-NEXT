package com.espflashernext.app.ui

import com.espflashernext.app.esp.ChipInfo
import com.espflashernext.app.esp.FlashProgress
import com.espflashernext.app.firmware.FirmwareFile
import com.espflashernext.app.usb.UsbDeviceInfo

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR,
}

data class LogEntry(
    val id: Long,
    val time: String,
    val level: LogLevel,
    val message: String,
)

enum class AppTab(val label: String) {
    FLASH("刷写"),
    MONITOR("串口"),
    SETTINGS("设置"),
    ABOUT("关于"),
}

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class ChipDetails(
    val name: String,
    val chipId: Int,
    val transportName: String,
    val baudRate: Int,
)

data class SerialMonitorState(
    val visible: Boolean = false,
    val isOpen: Boolean = false,
    val isOpening: Boolean = false,
    val text: String = "",
    val baudRate: Int = 115_200,
    val hexSend: Boolean = false,
    val sendNewline: Boolean = true,
    val autoScroll: Boolean = true,
    val resetOnOpen: Boolean = true,
    val receivedBytes: Long = 0,
    val error: String? = null,
)

data class FlashUiState(
    val devices: List<UsbDeviceInfo> = emptyList(),
    val selectedDevice: UsbDeviceInfo? = null,
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val chip: ChipDetails? = null,
    val chipInfo: ChipInfo? = null,
    val isReadingChipInfo: Boolean = false,
    val isErasing: Boolean = false,
    val eraseStage: String? = null,
    val firmware: List<FirmwareFile> = emptyList(),
    val baudRate: Int = 460_800,
    val verify: Boolean = true,
    val autoReset: Boolean = true,
    val isFlashing: Boolean = false,
    val progress: FlashProgress? = null,
    val isRamLoading: Boolean = false,
    val ramProgress: FlashProgress? = null,
    val logs: List<LogEntry> = emptyList(),
    val error: String? = null,
    val permissionPending: Boolean = false,
    val monitor: SerialMonitorState = SerialMonitorState(),
    val selectedTab: AppTab = AppTab.FLASH,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val keepScreenOn: Boolean = true,
) {
    val isConnected: Boolean get() = status == ConnectionStatus.CONNECTED
    val isBusy: Boolean get() = isFlashing || isErasing || isReadingChipInfo || isRamLoading
    val canFlash: Boolean get() = isConnected && firmware.isNotEmpty() && !isBusy
    val canRamLoad: Boolean get() = isConnected && firmware.size == 1 && !isBusy
}
