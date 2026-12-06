package com.espflashernext.app.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.espflashernext.app.esp.EspCancelledException
import com.espflashernext.app.esp.EspChip
import com.espflashernext.app.esp.EspException
import com.espflashernext.app.esp.EspFlasher
import com.espflashernext.app.esp.FlashOptions
import com.espflashernext.app.esp.FlashProgress
import com.espflashernext.app.esp.ResetMode
import com.espflashernext.app.esp.SerialTransport
import com.espflashernext.app.firmware.FirmwareFile
import com.espflashernext.app.firmware.FirmwareReader
import com.espflashernext.app.usb.UsbActions
import com.espflashernext.app.usb.UsbDeviceInfo
import com.espflashernext.app.usb.UsbDeviceRepository
import com.espflashernext.app.usb.UsbSerialTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class FlashViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val MAX_LOG_LINES = 200
        private const val INITIAL_BAUD_RATE = 115_200
    }

    private val app = application
    private val usbManager = application.getSystemService(Context.USB_SERVICE) as UsbManager
    private val firmwareReader = FirmwareReader(application.contentResolver)

    private val _uiState = MutableStateFlow(FlashUiState())
    val uiState: StateFlow<FlashUiState> = _uiState.asStateFlow()

    @Volatile
    private var transport: SerialTransport? = null

    @Volatile
    private var flasher: EspFlasher? = null
    private var connectJob: Job? = null
    private var flashJob: Job? = null
    private var pendingDeviceId: Int? = null

    @Volatile
    private var connectionGeneration = 0
    private var logCounter = 0L

    init {
        refreshDevices()
        addLog("ESP Flasher NEXT 已启动")
    }

    fun refreshDevices() {
        val devices = UsbDeviceRepository.list(usbManager)
        val state = _uiState.value
        val previousDeviceId = state.selectedDevice?.id
        val selected = previousDeviceId?.let { id ->
            devices.firstOrNull { it.id == id }
        } ?: devices.firstOrNull()

        if (state.isConnected &&
            previousDeviceId != null &&
            devices.none { it.id == previousDeviceId }
        ) {
            handleDeviceLost()
        }

        _uiState.update {
            it.copy(
                devices = devices,
                selectedDevice = selected,
            )
        }
    }

    fun requestPermission(device: UsbDeviceInfo) {
        if (usbManager.hasPermission(device.device)) {
            connect(device)
            return
        }

        pendingDeviceId = device.id
        val intent = Intent(UsbActions.ACTION_USB_PERMISSION).setPackage(app.packageName)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags = flags or PendingIntent.FLAG_MUTABLE
        }
        val pendingIntent = PendingIntent.getBroadcast(app, 0, intent, flags)

        try {
            usbManager.requestPermission(device.device, pendingIntent)
        } catch (e: Exception) {
            pendingDeviceId = null
            addLog("请求 USB 权限失败：${e.message}", LogLevel.ERROR)
            _uiState.update { it.copy(permissionPending = false, error = "请求 USB 权限失败") }
            return
        }
        _uiState.update {
            it.copy(
                selectedDevice = device,
                permissionPending = true,
                error = null,
            )
        }
        addLog("正在请求 USB 权限…")
    }

    fun onUsbPermissionResult(device: UsbDevice?, granted: Boolean) {
        val expectedDeviceId = pendingDeviceId
        pendingDeviceId = null
        _uiState.update { it.copy(permissionPending = false) }

        if (device == null) {
            addLog("USB 权限回调没有设备信息", LogLevel.ERROR)
            return
        }
        if (expectedDeviceId != null && expectedDeviceId != device.deviceId) {
            addLog("忽略了不匹配的 USB 权限回调", LogLevel.WARN)
            return
        }

        if (!granted) {
            addLog("USB 权限被拒绝，请重新连接开发板后重试", LogLevel.ERROR)
            _uiState.update {
                it.copy(error = "USB 权限被拒绝")
            }
            return
        }

        refreshDevices()
        val info = UsbDeviceRepository.list(usbManager)
            .firstOrNull { it.id == device.deviceId }
        if (info != null) {
            connect(info)
        } else {
            addLog("USB 设备已不可用，请重新连接", LogLevel.WARN)
        }
    }

    fun connect(info: UsbDeviceInfo) {
        if (_uiState.value.isFlashing) {
            addLog("刷写进行中，暂时不能切换设备", LogLevel.WARN)
            return
        }
        if (!usbManager.hasPermission(info.device)) {
            requestPermission(info)
            return
        }

        val generation = ++connectionGeneration
        connectJob?.cancel()
        closeConnection()

        _uiState.update {
            it.copy(
                selectedDevice = info,
                status = ConnectionStatus.CONNECTING,
                chip = null,
                error = null,
                progress = null,
            )
        }
        if (!_uiState.value.autoReset) {
            addLog("自动复位已关闭，请确认开发板已手动进入下载模式", LogLevel.WARN)
        }
        addLog("正在连接 ${info.displayName}（${info.vidPid}）…")

        connectJob = viewModelScope.launch(Dispatchers.IO) {
            var newTransport: UsbSerialTransport? = null
            try {
                val opened = UsbSerialTransport.open(
                    usbManager = usbManager,
                    device = info.device,
                    baudRate = INITIAL_BAUD_RATE,
                )
                newTransport = opened
                if (generation != connectionGeneration) {
                    opened.close()
                    return@launch
                }
                val newFlasher = EspFlasher(opened) { message ->
                    addLog(message)
                }
                transport = opened
                flasher = newFlasher

                val chip = newFlasher.connect(
                    resetMode = if (_uiState.value.autoReset) {
                        ResetMode.DEFAULT
                    } else {
                        ResetMode.NO_RESET
                    },
                )
                if (generation != connectionGeneration) {
                    newFlasher.close()
                    return@launch
                }
                val details = chipDetails(chip, opened)
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.CONNECTED,
                        chip = details,
                        error = null,
                    )
                }
                addLog("已连接 ${chip.name}，等待选择固件", LogLevel.SUCCESS)
            } catch (e: CancellationException) {
                newTransport?.close()
                throw e
            } catch (e: Exception) {
                newTransport?.close()
                if (generation == connectionGeneration) {
                    transport = null
                    flasher = null
                    val message = friendlyMessage(e)
                    addLog(message, LogLevel.ERROR)
                    _uiState.update {
                        it.copy(
                            status = ConnectionStatus.DISCONNECTED,
                            chip = null,
                            error = message,
                        )
                    }
                }
            }
        }
    }

    fun disconnect() {
        if (_uiState.value.isFlashing) {
            addLog("正在取消刷写…", LogLevel.WARN)
        }
        connectionGeneration++
        connectJob?.cancel()
        flasher?.cancel()
        closeConnection()
        _uiState.update {
            it.copy(
                status = ConnectionStatus.DISCONNECTED,
                chip = null,
                isFlashing = false,
                progress = null,
                error = null,
            )
        }
        addLog("已断开连接")
    }

    fun addFirmware(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (_uiState.value.isFlashing) {
            addLog("刷写进行中，暂时不能添加固件", LogLevel.WARN)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val added = mutableListOf<FirmwareFile>()
            for (uri in uris) {
                try {
                    val file = firmwareReader.read(uri)
                    added += file
                    addLog(
                        "已添加 ${file.name}（${formatSize(file.size.toLong())}，偏移 ${com.espflashernext.app.firmware.OffsetParser.format(file.offset)}）",
                        LogLevel.SUCCESS,
                    )
                } catch (e: Exception) {
                    addLog("读取固件失败：${e.message}", LogLevel.ERROR)
                }
            }
            if (added.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(firmware = state.firmware + added)
                }
            }
        }
    }

    fun removeFirmware(id: String) {
        if (_uiState.value.isFlashing) return
        _uiState.update { state ->
            state.copy(firmware = state.firmware.filterNot { it.id == id })
        }
    }

    fun updateOffset(id: String, offset: Long) {
        if (_uiState.value.isFlashing) return
        _uiState.update { state ->
            state.copy(
                firmware = state.firmware.map {
                    if (it.id == id) it.copy(offset = offset) else it
                },
            )
        }
    }

    fun setBaudRate(baudRate: Int) {
        if (_uiState.value.isFlashing) return
        _uiState.update { it.copy(baudRate = baudRate) }
    }

    fun setVerify(enabled: Boolean) {
        if (_uiState.value.isFlashing) return
        _uiState.update { it.copy(verify = enabled) }
    }

    fun setAutoReset(enabled: Boolean) {
        if (_uiState.value.isFlashing) return
        _uiState.update { it.copy(autoReset = enabled) }
    }

    fun selectDevice(info: UsbDeviceInfo) {
        if (_uiState.value.isFlashing || _uiState.value.permissionPending) return
        if (_uiState.value.selectedDevice?.id == info.id) return
        if (_uiState.value.isConnected || _uiState.value.status == ConnectionStatus.CONNECTING) {
            disconnect()
        }
        _uiState.update {
            it.copy(
                selectedDevice = info,
                error = null,
            )
        }
    }

    fun clearFirmware() {
        if (_uiState.value.isFlashing) return
        _uiState.update { it.copy(firmware = emptyList()) }
        addLog("已清空固件列表")
    }

    fun startFlash() {
        val state = _uiState.value
        if (state.isFlashing) return
        val activeFlasher = flasher
        if (activeFlasher == null || !state.isConnected) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        if (state.firmware.isEmpty()) {
            _uiState.update { it.copy(error = "请先添加固件文件") }
            return
        }
        val validationError = validateFirmware(state.firmware)
        if (validationError != null) {
            _uiState.update { it.copy(error = validationError) }
            addLog(validationError, LogLevel.ERROR)
            return
        }

        val images = state.firmware.map { it.toFlashImage() }
        val total = images.sumOf { it.data.size.toLong() }
        _uiState.update {
            it.copy(
                isFlashing = true,
                error = null,
                progress = FlashProgress("准备刷写", 0, total, 0f),
            )
        }
        addLog(
            "开始刷写 ${images.size} 个文件，共 ${formatSize(total)}，波特率 ${state.baudRate}，校验=${if (state.verify) "开启" else "关闭"}",
        )

        flashJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                activeFlasher.flash(
                    images = images,
                    options = FlashOptions(
                        baudRate = state.baudRate,
                        verify = state.verify,
                    ),
                ) { progress ->
                    _uiState.update { it.copy(progress = progress) }
                }
                addLog("刷写成功，设备已重启", LogLevel.SUCCESS)
                _uiState.update {
                    it.copy(
                        isFlashing = false,
                        progress = FlashProgress("完成", total, total, 1f),
                    )
                }
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                    )
                }
            } catch (e: EspCancelledException) {
                addLog("刷写已取消", LogLevel.WARN)
                _uiState.update { it.copy(isFlashing = false) }
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                    )
                }
            } catch (e: CancellationException) {
                closeConnection()
                throw e
            } catch (e: Exception) {
                val message = friendlyMessage(e)
                addLog(message, LogLevel.ERROR)
                _uiState.update {
                    it.copy(
                        isFlashing = false,
                        error = message,
                    )
                }
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                    )
                }
            }
        }
    }

    fun cancelFlash() {
        if (!_uiState.value.isFlashing) return
        flasher?.cancel()
        addLog("正在取消刷写，请稍候…", LogLevel.WARN)
    }

    fun rebootDevice() {
        if (_uiState.value.isFlashing) return
        val activeFlasher = flasher
        if (activeFlasher == null || !_uiState.value.isConnected) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        addLog("正在重启设备…")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val confirmed = activeFlasher.reboot()
                if (confirmed) {
                    addLog("已发送重启命令，设备将运行 Flash 中的固件", LogLevel.SUCCESS)
                } else {
                    addLog("重启命令未收到确认，设备可能仍在下载模式", LogLevel.WARN)
                }
            } catch (e: Exception) {
                addLog(friendlyMessage(e), LogLevel.ERROR)
            } finally {
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                    )
                }
            }
        }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun handleDeviceLost() {
        connectionGeneration++
        flasher?.cancel()
        closeConnection()
        _uiState.update {
            it.copy(
                status = ConnectionStatus.DISCONNECTED,
                chip = null,
                isFlashing = false,
                progress = null,
            )
        }
        addLog("USB 设备已断开", LogLevel.WARN)
    }

    private fun closeConnection() {
        val currentFlasher = flasher
        val currentTransport = transport
        flasher = null
        transport = null
        currentFlasher?.close()
        currentTransport?.close()
    }

    private fun chipDetails(chip: EspChip, transport: SerialTransport): ChipDetails {
        val transportName = when {
            transport.isUsbJtag -> "USB-Serial/JTAG"
            transport.usbVendorId == 0x303A -> "USB-OTG / 原生 USB"
            else -> "USB-UART 桥接"
        }
        return ChipDetails(
            name = chip.name,
            chipId = chip.chipId,
            transportName = transportName,
            baudRate = transport.baudRate,
        )
    }

    private fun addLog(message: String, level: LogLevel = LogLevel.INFO) {
        val entry = LogEntry(
            id = ++logCounter,
            time = DateFormat.format("HH:mm:ss", System.currentTimeMillis()).toString(),
            level = level,
            message = message,
        )
        _uiState.update { state ->
            state.copy(logs = (state.logs + entry).takeLast(MAX_LOG_LINES))
        }
    }

    private fun friendlyMessage(error: Exception): String {
        val prefix = when (error) {
            is EspException -> "连接/刷写错误"
            is IOException -> "串口错误"
            else -> "操作失败"
        }
        return "$prefix：${error.message ?: error.javaClass.simpleName}"
    }

    private fun validateFirmware(files: List<FirmwareFile>): String? {
        val maxEnd = 32L * 1024 * 1024
        files.forEach { file ->
            if (file.data.isEmpty()) return "${file.name} 是空文件"
            if (file.offset < 0) return "${file.name} 的偏移不能为负数"
            if (file.offset + file.size > maxEnd) {
                return "${file.name} 超出了 32 MB 的 Flash 地址范围"
            }
        }
        val sorted = files.sortedBy { it.offset }
        for (index in 1 until sorted.size) {
            val previous = sorted[index - 1]
            val current = sorted[index]
            if (current.offset < previous.offset + previous.size) {
                return "固件地址范围重叠：${previous.name} 与 ${current.name}"
            }
        }
        return null
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> "%.2f MB".format(bytes / 1024.0 / 1024.0)
            bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    override fun onCleared() {
        connectionGeneration++
        connectJob?.cancel()
        flasher?.cancel()
        flashJob?.cancel()
        closeConnection()
        super.onCleared()
    }
}
