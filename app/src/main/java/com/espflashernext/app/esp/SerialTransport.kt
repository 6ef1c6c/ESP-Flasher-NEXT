package com.espflashernext.app.esp

/** Blocking serial transport used by the ESP protocol. */
interface SerialTransport {
    val baudRate: Int
    fun setBaudRate(baudRate: Int)

    fun write(data: ByteArray)
    fun read(buffer: ByteArray, timeoutMs: Int): Int
    fun purgeInput()

    fun setDtr(value: Boolean)
    fun setRts(value: Boolean)

    val usbVendorId: Int?
    val isUsbJtag: Boolean

    fun close()
}
