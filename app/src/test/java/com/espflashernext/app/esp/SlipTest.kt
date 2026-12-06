package com.espflashernext.app.esp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class SlipTest {
    @Test
    fun encodeWrapsAndEscapesSpecialBytes() {
        val encoded = Slip.encode(byteArrayOf(0x01, 0xC0.toByte(), 0x02, 0xDB.toByte(), 0x03))
        assertArrayEquals(
            byteArrayOf(
                0xC0.toByte(),
                0x01,
                0xDB.toByte(),
                0xDC.toByte(),
                0x02,
                0xDB.toByte(),
                0xDD.toByte(),
                0x03,
                0xC0.toByte(),
            ),
            encoded,
        )
    }

    @Test
    fun readerDecodesEscapedPacket() {
        val transport = FakeTransport(
            byteArrayOf(0x00, 0x11) + Slip.encode(byteArrayOf(0xC0.toByte(), 0xDB.toByte(), 0x42)),
        )
        val packet = SlipReader(transport).readPacket(500)
        assertArrayEquals(byteArrayOf(0xC0.toByte(), 0xDB.toByte(), 0x42), packet)
        assertEquals(1, transport.readCalls)
    }

    private class FakeTransport(input: ByteArray) : SerialTransport {
        private val bytes = input
        private var position = 0
        var readCalls = 0

        override val baudRate: Int = 115_200
        override val usbVendorId: Int? = null
        override val usbProductId: Int? = null
        override val isUsbJtag: Boolean = false

        override fun setBaudRate(baudRate: Int) = Unit
        override fun write(data: ByteArray) = Unit
        override fun purgeInput() = Unit
        override fun setDtr(value: Boolean) = Unit
        override fun setRts(value: Boolean) = Unit
        override fun close() = Unit

        override fun read(buffer: ByteArray, timeoutMs: Int): Int {
            readCalls++
            if (position >= bytes.size) return 0
            val count = minOf(buffer.size, bytes.size - position)
            bytes.copyInto(buffer, 0, position, position + count)
            position += count
            return count
        }
    }
}
