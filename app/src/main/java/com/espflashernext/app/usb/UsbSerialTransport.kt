package com.espflashernext.app.usb

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import com.espflashernext.app.esp.SerialTransport
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import java.io.IOException

/**
 * USB host serial transport backed by usb-serial-for-android.
 *
 * Supported bridges include CDC-ACM (including the ESP32-S3/C3/C6 native USB peripheral), CH34x,
 * CP210x, FTDI and PL2303. No root access is required: Android grants the app a file descriptor
 * through UsbManager.
 */
class UsbSerialTransport private constructor(
    private val device: UsbDevice,
    private val port: UsbSerialPort,
    private val connection: UsbDeviceConnection,
    initialBaudRate: Int,
) : SerialTransport {

    companion object {
        private const val WRITE_TIMEOUT_MS = 5_000
        private const val ESPRESSIF_VID = 0x303A
        private const val USB_JTAG_SERIAL_PID = 0x1001

        fun open(
            usbManager: UsbManager,
            device: UsbDevice,
            baudRate: Int,
        ): UsbSerialTransport {
            val driver = UsbSerialProber.getDefaultProber().probeDevice(device)
                ?: throw IOException("该 USB 设备没有可用的串口驱动")

            val connection = usbManager.openDevice(device)
                ?: throw IOException("无法打开 USB 设备，请确认已授予 USB 权限")

            val port = driver.ports.firstOrNull()
            if (port == null) {
                connection.close()
                throw IOException("USB 设备没有可用的串口")
            }

            try {
                port.open(connection)
                port.setParameters(
                    baudRate,
                    8,
                    UsbSerialPort.STOPBITS_1,
                    UsbSerialPort.PARITY_NONE,
                )
                runCatching { port.setDTR(false) }
                runCatching { port.setRTS(false) }
            } catch (e: Exception) {
                runCatching { port.close() }
                runCatching { connection.close() }
                throw IOException("打开串口失败：${e.message}", e)
            }

            return UsbSerialTransport(device, port, connection, baudRate)
        }
    }

    @Volatile
    private var closed = false

    override var baudRate: Int = initialBaudRate
        private set

    override val usbVendorId: Int? get() = device.vendorId
    override val usbProductId: Int? get() = device.productId
    override val isUsbJtag: Boolean
        get() = device.vendorId == ESPRESSIF_VID && device.productId == USB_JTAG_SERIAL_PID

    override fun setBaudRate(baudRate: Int) {
        ensureOpen()
        port.setParameters(
            baudRate,
            8,
            UsbSerialPort.STOPBITS_1,
            UsbSerialPort.PARITY_NONE,
        )
        this.baudRate = baudRate
    }

    override fun write(data: ByteArray) {
        ensureOpen()
        port.write(data, WRITE_TIMEOUT_MS)
    }

    override fun read(buffer: ByteArray, timeoutMs: Int): Int {
        ensureOpen()
        return port.read(buffer, timeoutMs.coerceAtLeast(1))
    }

    override fun purgeInput() {
        if (closed) return
        runCatching { port.purgeHwBuffers(false, true) }
    }

    override fun setDtr(value: Boolean) {
        if (closed) return
        runCatching { port.setDTR(value) }
    }

    override fun setRts(value: Boolean) {
        if (closed) return
        runCatching { port.setRTS(value) }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { port.close() }
        runCatching { connection.close() }
    }

    private fun ensureOpen() {
        if (closed) throw IOException("串口已关闭")
    }
}
