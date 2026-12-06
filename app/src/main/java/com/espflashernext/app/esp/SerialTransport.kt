package com.espflashernext.app.esp

/**
 * A blocking serial transport. The Android implementation wraps a USB serial port; unit tests can
 * provide a fake implementation.
 */
interface SerialTransport {
    val baudRate: Int
    fun setBaudRate(baudRate: Int)

    fun write(data: ByteArray)
    fun read(buffer: ByteArray, timeoutMs: Int): Int
    fun purgeInput()

    fun setDtr(value: Boolean)
    fun setRts(value: Boolean)

    val usbVendorId: Int?
    val usbProductId: Int?
    val isUsbJtag: Boolean

    fun close()
}
