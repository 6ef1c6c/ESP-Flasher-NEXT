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
import com.espflashernext.app.esp.ChipInfo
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
import com.espflashernext.app.firmware.OffsetParser
import com.espflashernext.app.firmware.formatByteSize
import com.espflashernext.app.usb.UsbActions
import com.espflashernext.app.usb.UsbDeviceInfo
import com.espflashernext.app.usb.UsbDeviceRepository
import com.espflashernext.app.usb.UsbSerialTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

class FlashViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val MAX_LOG_LINES = 200
        private const val MAX_MONITOR_CHARS = 20_000
        private const val INITIAL_BAUD_RATE = 115_200
        private const val MONITOR_READ_TIMEOUT_MS = 100
        private val HEX_SEPARATORS = Regex("[\\s,;:]")
        private const val PREFS_NAME = "esp_flasher_prefs"
        private const val KEY_FLASH_BAUD = "flash_baud"
        private const val KEY_VERIFY = "verify"
        private const val KEY_AUTO_RESET = "auto_reset"
        private const val KEY_MONITOR_BAUD = "monitor_baud"
        private const val KEY_HEX_SEND = "hex_send"
        private const val KEY_SEND_NEWLINE = "send_newline"
        private const val KEY_AUTO_SCROLL = "auto_scroll"
        private const val KEY_MONITOR_RESET = "monitor_reset"
        private const val KEY_THEME = "theme"
        private const val KEY_KEEP_SCREEN = "keep_screen"
    }

    private enum class PermissionPurpose {
        CONNECT,
        MONITOR,
    }

    private val app = application
    private val usbManager = application.getSystemService(Context.USB_SERVICE) as UsbManager
    private val firmwareReader = FirmwareReader(application.contentResolver)
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        FlashUiState(
            baudRate = prefs.getInt(KEY_FLASH_BAUD, 460_800),
            verify = prefs.getBoolean(KEY_VERIFY, true),
            autoReset = prefs.getBoolean(KEY_AUTO_RESET, true),
            themeMode = runCatching {
                AppThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: AppThemeMode.SYSTEM.name)
            }.getOrDefault(AppThemeMode.SYSTEM),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN, true),
            monitor = SerialMonitorState(
                baudRate = prefs.getInt(KEY_MONITOR_BAUD, 115_200),
                hexSend = prefs.getBoolean(KEY_HEX_SEND, false),
                sendNewline = prefs.getBoolean(KEY_SEND_NEWLINE, true),
                autoScroll = prefs.getBoolean(KEY_AUTO_SCROLL, true),
                resetOnOpen = prefs.getBoolean(KEY_MONITOR_RESET, true),
            ),
        ),
    )
    val uiState: StateFlow<FlashUiState> = _uiState.asStateFlow()

    @Volatile
    private var transport: SerialTransport? = null

    @Volatile
    private var flasher: EspFlasher? = null
    private var connectJob: Job? = null
    private var flashJob: Job? = null
    private var pendingDeviceId: Int? = null
    private var pendingPermissionPurpose = PermissionPurpose.CONNECT

    @Volatile
    private var monitorTransport: UsbSerialTransport? = null

    @Volatile
    private var monitorJob: Job? = null

    @Volatile
    private var monitorGeneration = 0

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
        val deviceLost = previousDeviceId != null && devices.none { it.id == previousDeviceId }

        if (deviceLost && state.isConnected) {
            handleDeviceLost()
        }
        if (deviceLost && (state.monitor.isOpen || state.monitor.isOpening)) {
            stopMonitor(keepVisible = true, error = "USB 设备已断开")
        }

        _uiState.update {
            it.copy(
                devices = devices,
                selectedDevice = selected,
            )
        }
    }

    fun requestPermission(device: UsbDeviceInfo) {
        requestPermission(device, PermissionPurpose.CONNECT)
    }

    private fun requestPermission(device: UsbDeviceInfo, purpose: PermissionPurpose) {
        if (usbManager.hasPermission(device.device)) {
            when (purpose) {
                PermissionPurpose.CONNECT -> connect(device)
                PermissionPurpose.MONITOR -> startMonitor()
            }
            return
        }

        pendingDeviceId = device.id
        pendingPermissionPurpose = purpose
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
            pendingPermissionPurpose = PermissionPurpose.CONNECT
            addLog("请求 USB 权限失败：${e.message}", LogLevel.ERROR)
            _uiState.update { it.copy(permissionPending = false, error = "请求 USB 权限失败") }
            if (purpose == PermissionPurpose.MONITOR) {
                updateMonitor { it.copy(error = "请求 USB 权限失败") }
            }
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
        val purpose = pendingPermissionPurpose
        pendingDeviceId = null
        pendingPermissionPurpose = PermissionPurpose.CONNECT
        _uiState.update { it.copy(permissionPending = false) }

        if (device == null) {
            addLog("USB 权限回调没有设备信息", LogLevel.ERROR)
            if (purpose == PermissionPurpose.MONITOR) {
                updateMonitor { it.copy(error = "USB 权限回调没有设备信息") }
            }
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
            if (purpose == PermissionPurpose.MONITOR) {
                updateMonitor { it.copy(error = "USB 权限被拒绝") }
            }
            return
        }

        refreshDevices()
        val info = UsbDeviceRepository.list(usbManager)
            .firstOrNull { it.id == device.deviceId }
        if (info == null) {
            addLog("USB 设备已不可用，请重新连接", LogLevel.WARN)
            return
        }
        when (purpose) {
            PermissionPurpose.CONNECT -> connect(info)
            PermissionPurpose.MONITOR -> {
                if (_uiState.value.monitor.visible) {
                    startMonitor()
                }
            }
        }
    }

    fun connect(info: UsbDeviceInfo) {
        if (_uiState.value.isBusy) {
            addLog("操作进行中，暂时不能切换设备", LogLevel.WARN)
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
                chipInfo = null,
                error = null,
                progress = null,
                isRamLoading = false,
                ramProgress = null,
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
        val state = _uiState.value
        if (state.isErasing || state.isReadingChipInfo || state.isRamLoading) {
            addLog("操作进行中，暂时不能断开连接", LogLevel.WARN)
            return
        }
        if (state.isFlashing) {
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
                chipInfo = null,
                isFlashing = false,
                isReadingChipInfo = false,
                isErasing = false,
                eraseStage = null,
                isRamLoading = false,
                ramProgress = null,
                progress = null,
                error = null,
            )
        }
        addLog("已断开连接")
    }

    fun addFirmware(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (_uiState.value.isBusy) {
            addLog("操作进行中，暂时不能添加固件", LogLevel.WARN)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val added = mutableListOf<FirmwareFile>()
            for (uri in uris) {
                try {
                    val file = firmwareReader.read(uri)
                    added += file
                    addLog(
                        "已添加 ${file.name}（${formatByteSize(file.size.toLong())}，" +
                            "偏移 ${OffsetParser.format(file.offset)}）",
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
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            state.copy(firmware = state.firmware.filterNot { it.id == id })
        }
    }

    fun updateOffset(id: String, offset: Long) {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            state.copy(
                firmware = state.firmware.map {
                    if (it.id == id) it.copy(offset = offset) else it
                },
            )
        }
    }

    fun setBaudRate(baudRate: Int) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(baudRate = baudRate) }
        prefs.edit().putInt(KEY_FLASH_BAUD, baudRate).apply()
    }

    fun setVerify(enabled: Boolean) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(verify = enabled) }
        prefs.edit().putBoolean(KEY_VERIFY, enabled).apply()
    }

    fun setAutoReset(enabled: Boolean) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(autoReset = enabled) }
        prefs.edit().putBoolean(KEY_AUTO_RESET, enabled).apply()
    }

    fun setThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setKeepScreenOn(enabled: Boolean) {
        _uiState.update { it.copy(keepScreenOn = enabled) }
        prefs.edit().putBoolean(KEY_KEEP_SCREEN, enabled).apply()
    }

    fun selectDevice(info: UsbDeviceInfo) {
        if (_uiState.value.isBusy || _uiState.value.permissionPending) return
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
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(firmware = emptyList()) }
        addLog("已清空固件列表")
    }

    fun selectTab(tab: AppTab) {
        val state = _uiState.value
        if (state.selectedTab == tab) return
        if (tab == AppTab.MONITOR && state.isBusy) {
            addLog("操作进行中，暂时不能打开串口助手", LogLevel.WARN)
            return
        }
        if (state.selectedTab == AppTab.MONITOR) {
            stopMonitor(keepVisible = false)
        }
        _uiState.update {
            it.copy(
                selectedTab = tab,
                error = null,
                monitor = it.monitor.copy(visible = tab == AppTab.MONITOR, error = null),
            )
        }
        if (tab == AppTab.MONITOR) {
            startMonitor()
        }
    }

    fun openMonitor() = selectTab(AppTab.MONITOR)

    fun closeMonitor() = selectTab(AppTab.FLASH)

    fun stopMonitorPort() {
        stopMonitor(keepVisible = true)
    }

    fun startMonitor() {
        val state = _uiState.value
        if (!state.monitor.visible) return
        if (state.monitor.isOpen || state.monitor.isOpening) return
        if (state.isBusy) {
            updateMonitor { it.copy(error = "操作进行中，不能打开串口助手") }
            return
        }

        val info = state.selectedDevice
        if (info == null) {
            updateMonitor { it.copy(error = "请先在主页选择 USB 设备") }
            return
        }
        if (!usbManager.hasPermission(info.device)) {
            requestPermission(info, PermissionPurpose.MONITOR)
            return
        }

        val switching = flasher != null || transport != null
        if (switching) {
            addLog("正在关闭刷写连接，切换到串口助手…")
            disconnect()
        }

        val baudRate = state.monitor.baudRate
        val generation = ++monitorGeneration
        updateMonitor { it.copy(isOpening = true, error = null) }

        monitorJob = viewModelScope.launch(Dispatchers.IO) {
            var opened: UsbSerialTransport? = null
            try {
                if (switching) delay(200)
                var port: UsbSerialTransport? = null
                var lastError: Exception? = null
                for (attempt in 0 until 2) {
                    try {
                        port = UsbSerialTransport.open(
                            usbManager = usbManager,
                            device = info.device,
                            baudRate = baudRate,
                        )
                        break
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt == 0) delay(250)
                    }
                }
                val openedPort = port ?: throw (lastError ?: IOException("无法打开串口"))
                opened = openedPort
                if (generation != monitorGeneration || !isActive || !_uiState.value.monitor.visible) {
                    openedPort.close()
                    return@launch
                }

                monitorTransport = openedPort
                updateMonitor {
                    it.copy(
                        isOpen = true,
                        isOpening = false,
                        error = null,
                    )
                }
                addLog("串口助手已打开：${info.displayName} @ $baudRate", LogLevel.SUCCESS)

                if (_uiState.value.monitor.resetOnOpen) {
                    try {
                        openedPort.setDtr(false)
                        openedPort.setRts(true)
                        delay(100)
                        openedPort.setRts(false)
                        addLog("已发送复位脉冲，设备应开始运行固件")
                    } catch (e: Exception) {
                        addLog("自动复位失败：${e.message}", LogLevel.WARN)
                    }
                }

                val buffer = ByteArray(4096)
                while (isActive && generation == monitorGeneration) {
                    val count = openedPort.read(buffer, MONITOR_READ_TIMEOUT_MS)
                    if (count > 0) {
                        appendMonitorBytes(buffer, count)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == monitorGeneration && _uiState.value.monitor.visible) {
                    val message = "串口错误：${e.message ?: e.javaClass.simpleName}"
                    addLog(message, LogLevel.ERROR)
                    updateMonitor { it.copy(error = message) }
                }
            } finally {
                if (monitorTransport === opened) {
                    monitorTransport = null
                    updateMonitor {
                        it.copy(
                            isOpen = false,
                            isOpening = false,
                        )
                    }
                }
                opened?.close()
                if (generation == monitorGeneration) {
                    updateMonitor {
                        it.copy(
                            isOpen = false,
                            isOpening = false,
                        )
                    }
                    monitorJob = null
                }
            }
        }
    }

    fun setMonitorBaudRate(baudRate: Int) {
        if (baudRate == _uiState.value.monitor.baudRate) return
        updateMonitor { it.copy(baudRate = baudRate) }
        prefs.edit().putInt(KEY_MONITOR_BAUD, baudRate).apply()
        val currentTransport = monitorTransport ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                currentTransport.setBaudRate(baudRate)
                addLog("串口助手波特率切换为 $baudRate", LogLevel.SUCCESS)
                updateMonitor { it.copy(error = null) }
            } catch (e: Exception) {
                val message = "切换串口波特率失败：${e.message}"
                addLog(message, LogLevel.ERROR)
                updateMonitor { it.copy(error = message) }
            }
        }
    }

    fun resetMonitorDevice() {
        val currentTransport = monitorTransport ?: return
        addLog("正在复位设备…")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                currentTransport.setDtr(false)
                currentTransport.setRts(true)
                delay(100)
                currentTransport.setRts(false)
                delay(100)
                addLog("已发送复位脉冲", LogLevel.SUCCESS)
            } catch (e: Exception) {
                val message = "复位设备失败：${e.message}"
                addLog(message, LogLevel.ERROR)
                updateMonitor { it.copy(error = message) }
            }
        }
    }

    fun setMonitorHexSend(enabled: Boolean) {
        updateMonitor { it.copy(hexSend = enabled) }
        prefs.edit().putBoolean(KEY_HEX_SEND, enabled).apply()
    }

    fun setMonitorSendNewline(enabled: Boolean) {
        updateMonitor { it.copy(sendNewline = enabled) }
        prefs.edit().putBoolean(KEY_SEND_NEWLINE, enabled).apply()
    }

    fun setMonitorAutoScroll(enabled: Boolean) {
        updateMonitor { it.copy(autoScroll = enabled) }
        prefs.edit().putBoolean(KEY_AUTO_SCROLL, enabled).apply()
    }

    fun setMonitorResetOnOpen(enabled: Boolean) {
        updateMonitor { it.copy(resetOnOpen = enabled) }
        prefs.edit().putBoolean(KEY_MONITOR_RESET, enabled).apply()
    }

    fun clearMonitorText() {
        updateMonitor { it.copy(text = "", receivedBytes = 0) }
    }

    fun sendMonitorText(input: String): Boolean {
        val monitor = _uiState.value.monitor
        if (!monitor.isOpen) {
            updateMonitor { it.copy(error = "请先打开串口") }
            return false
        }
        val currentTransport = monitorTransport
        if (currentTransport == null) {
            updateMonitor { it.copy(error = "串口尚未打开") }
            return false
        }

        val data = try {
            val payload = if (monitor.hexSend) {
                parseHexBytes(input)
            } else {
                input.toByteArray(Charsets.UTF_8)
            }
            if (monitor.sendNewline) payload + byteArrayOf(0x0D, 0x0A) else payload
        } catch (e: IllegalArgumentException) {
            updateMonitor { it.copy(error = e.message ?: "发送内容格式错误") }
            return false
        }
        if (data.isEmpty()) return false

        viewModelScope.launch(Dispatchers.IO) {
            try {
                currentTransport.write(data)
                val echo = if (monitor.hexSend) {
                    data.joinToString(separator = " ") { "%02X".format(it.toInt() and 0xFF) }
                } else {
                    input
                }
                appendMonitorText("> $echo\n")
                updateMonitor { it.copy(error = null) }
            } catch (e: Exception) {
                val message = "串口发送失败：${e.message}"
                addLog(message, LogLevel.ERROR)
                updateMonitor { it.copy(error = message) }
            }
        }
        return true
    }

    private fun updateMonitor(transform: (SerialMonitorState) -> SerialMonitorState) {
        _uiState.update { state ->
            state.copy(monitor = transform(state.monitor))
        }
    }

    private fun appendMonitorBytes(buffer: ByteArray, count: Int) {
        val text = String(buffer, 0, count, Charsets.UTF_8)
        _uiState.update { state ->
            state.copy(
                monitor = state.monitor.copy(
                    text = (state.monitor.text + text).takeLast(MAX_MONITOR_CHARS),
                    receivedBytes = state.monitor.receivedBytes + count,
                ),
            )
        }
    }

    private fun appendMonitorText(text: String) {
        if (text.isEmpty()) return
        _uiState.update { state ->
            val combined = (state.monitor.text + text).takeLast(MAX_MONITOR_CHARS)
            state.copy(monitor = state.monitor.copy(text = combined))
        }
    }

    private fun stopMonitor(keepVisible: Boolean, error: String? = null) {
        monitorGeneration++
        monitorJob?.cancel()
        monitorJob = null
        monitorTransport?.close()
        monitorTransport = null
        _uiState.update { state ->
            state.copy(
                monitor = state.monitor.copy(
                    visible = keepVisible,
                    isOpen = false,
                    isOpening = false,
                    error = if (keepVisible) error ?: state.monitor.error else null,
                ),
            )
        }
    }

    private fun parseHexBytes(input: String): ByteArray {
        val cleaned = input.trim()
            .removePrefix("0x")
            .removePrefix("0X")
            .replace("_", "")
            .replace(HEX_SEPARATORS, "")
        if (cleaned.isEmpty()) return ByteArray(0)
        if (cleaned.length % 2 != 0) {
            throw IllegalArgumentException("HEX 字符数量必须为偶数")
        }
        if (cleaned.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) {
            throw IllegalArgumentException("HEX 中包含非法字符")
        }
        return ByteArray(cleaned.length / 2) { index ->
            cleaned.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun startFlash() {
        val state = _uiState.value
        if (state.isFlashing) return
        if (state.isErasing || state.isReadingChipInfo || state.isRamLoading) {
            _uiState.update { it.copy(error = "操作进行中，请稍候") }
            return
        }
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
            "开始刷写 ${images.size} 个文件，共 ${formatByteSize(total)}，" +
                "波特率 ${state.baudRate}，校验=${if (state.verify) "开启" else "关闭"}",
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
                        chipInfo = null,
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
                        chipInfo = null,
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
                        chipInfo = null,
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
        if (_uiState.value.isBusy) return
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
                        chipInfo = null,
                    )
                }
            }
        }
    }

    fun readChipInfo() {
        val state = _uiState.value
        if (state.isBusy) return
        if (!state.isConnected) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        val activeFlasher = flasher
        if (activeFlasher == null) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        _uiState.update { it.copy(isReadingChipInfo = true, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val info: ChipInfo = activeFlasher.readChipInfo()
                _uiState.update {
                    it.copy(
                        isReadingChipInfo = false,
                        chipInfo = info,
                        error = null,
                    )
                }
                val details = buildList<String> {
                    info.mac?.let { add("MAC $it") }
                    info.flashSize?.let { add("Flash ${formatByteSize(it)}") }
                    info.flashId?.let { add("Flash ID 0x%06X".format(Locale.US, it)) }
                }
                addLog(
                    "芯片信息：${info.chipName}" +
                        if (details.isNotEmpty()) " · ${details.joinToString(" · ")}" else "",
                    LogLevel.SUCCESS,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = friendlyMessage(e)
                addLog(message, LogLevel.ERROR)
                _uiState.update {
                    it.copy(isReadingChipInfo = false, error = message)
                }
            }
        }
    }

    fun eraseChip() {
        val state = _uiState.value
        if (state.isBusy) return
        if (!state.isConnected) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        val activeFlasher = flasher
        if (activeFlasher == null) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        _uiState.update {
            it.copy(
                isErasing = true,
                eraseStage = "准备擦除…",
                error = null,
                progress = null,
            )
        }
        addLog("开始擦除 Flash 芯片…")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                activeFlasher.eraseChip { stage ->
                    _uiState.update { it.copy(eraseStage = stage) }
                }
                addLog("Flash 擦除完成，设备仍处于下载模式", LogLevel.SUCCESS)
                _uiState.update {
                    it.copy(
                        isErasing = false,
                        eraseStage = null,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = friendlyMessage(e)
                addLog(message, LogLevel.ERROR)
                closeConnection()
                _uiState.update {
                    it.copy(
                        isErasing = false,
                        eraseStage = null,
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                        chipInfo = null,
                        error = message,
                    )
                }
            }
        }
    }

    fun loadRam() {
        val state = _uiState.value
        if (state.isBusy) return
        if (!state.isConnected) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        val activeFlasher = flasher
        if (activeFlasher == null) {
            _uiState.update { it.copy(error = "请先连接开发板") }
            return
        }
        if (state.firmware.isEmpty()) {
            _uiState.update { it.copy(error = "请先添加一个可执行镜像") }
            return
        }
        if (state.firmware.size > 1) {
            _uiState.update { it.copy(error = "临时加载仅支持单个镜像文件，请移除多余固件") }
            return
        }
        val image = state.firmware.first()
        val total = image.size.toLong()
        _uiState.update {
            it.copy(
                isRamLoading = true,
                ramProgress = FlashProgress("准备加载到内存", 0, total, 0f),
                error = null,
            )
        }
        addLog("开始临时加载 ${image.name} 到内存运行（${formatByteSize(total)}）…")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                activeFlasher.loadRam(image.data) { progress ->
                    _uiState.update { it.copy(ramProgress = progress) }
                }
                addLog("已加载到内存并开始运行：${image.name}", LogLevel.SUCCESS)
                _uiState.update {
                    it.copy(
                        isRamLoading = false,
                        ramProgress = null,
                        error = null,
                    )
                }
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                        chipInfo = null,
                    )
                }
            } catch (e: EspCancelledException) {
                addLog("内存加载已取消", LogLevel.WARN)
                _uiState.update {
                    it.copy(
                        isRamLoading = false,
                        ramProgress = null,
                    )
                }
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                        chipInfo = null,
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
                        isRamLoading = false,
                        ramProgress = null,
                        error = message,
                    )
                }
                closeConnection()
                _uiState.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        chip = null,
                        chipInfo = null,
                    )
                }
            }
        }
    }

    fun cancelRamLoad() {
        if (!_uiState.value.isRamLoading) return
        flasher?.cancel()
        addLog("正在取消内存加载，请稍候…", LogLevel.WARN)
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
                chipInfo = null,
                isFlashing = false,
                isReadingChipInfo = false,
                isErasing = false,
                eraseStage = null,
                isRamLoading = false,
                ramProgress = null,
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

    override fun onCleared() {
        connectionGeneration++
        connectJob?.cancel()
        flasher?.cancel()
        flashJob?.cancel()
        closeConnection()
        stopMonitor(keepVisible = false)
        super.onCleared()
    }
}
