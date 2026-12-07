package com.espflashernext.app.ui

import com.espflashernext.app.esp.FlashProgress
import com.espflashernext.app.firmware.FirmwareFile
import com.espflashernext.app.usb.UsbDeviceInfo

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR,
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
    val error: String? = null,
)

data class FlashUiState(
    val devices: List<UsbDeviceInfo> = emptyList(),
    val selectedDevice: UsbDeviceInfo? = null,
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val chip: ChipDetails? = null,
    val firmware: List<FirmwareFile> = emptyList(),
    val baudRate: Int = 460_800,
    val verify: Boolean = true,
    val autoReset: Boolean = true,
    val isFlashing: Boolean = false,
    val progress: FlashProgress? = null,
    val logs: List<LogEntry> = emptyList(),
    val error: String? = null,
    val permissionPending: Boolean = false,
    val monitor: SerialMonitorState = SerialMonitorState(),
) {
    val isConnected: Boolean get() = status == ConnectionStatus.CONNECTED
    val canFlash: Boolean get() = isConnected && firmware.isNotEmpty() && !isFlashing
}
