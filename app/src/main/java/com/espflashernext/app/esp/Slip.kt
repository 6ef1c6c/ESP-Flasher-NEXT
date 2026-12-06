package com.espflashernext.app.esp

import java.io.ByteArrayOutputStream

/** SLIP framing used by the ESP ROM loader. */
object Slip {
    const val END = 0xC0
    const val ESC = 0xDB
    const val ESC_END = 0xDC
    const val ESC_ESC = 0xDD

    fun encode(payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(payload.size + 16)
        out.write(END)
        for (byte in payload) {
            when (byte.toInt() and 0xFF) {
                END -> {
                    out.write(ESC)
                    out.write(ESC_END)
                }

                ESC -> {
                    out.write(ESC)
                    out.write(ESC_ESC)
                }

                else -> out.write(byte.toInt())
            }
        }
        out.write(END)
        return out.toByteArray()
    }
}

/**
 * Reads SLIP packets from a [SerialTransport].
 *
 * Bytes before the first 0xC0 are ignored intentionally: after reset the ROM prints a boot log on
 * the same UART, and USB bridges can deliver stale bytes. A packet is complete when the trailing
 * 0xC0 is received.
 */
class SlipReader(private val transport: SerialTransport) {
    private val buffer = ByteArray(16 * 1024)
    private var position = 0
    private var length = 0

    fun reset() {
        position = 0
        length = 0
        transport.purgeInput()
    }

    fun readPacket(timeoutMs: Int): ByteArray {
        val deadline = System.nanoTime() + timeoutMs.coerceAtLeast(1) * 1_000_000L
        var partial: ByteArrayOutputStream? = null
        var escaped = false

        while (true) {
            if (position >= length) {
                val remainingMs = ((deadline - System.nanoTime()) / 1_000_000L).toInt()
                if (remainingMs <= 0) {
                    throw EspTimeoutException(
                        if (partial == null) "没有收到串口数据" else "数据包接收超时（已收到 ${partial.size()} 字节）",
                    )
                }
                val read = transport.read(buffer, remainingMs)
                if (read <= 0) {
                    if (System.nanoTime() >= deadline) {
                        throw EspTimeoutException("数据包接收超时")
                    }
                    continue
                }
                position = 0
                length = read
            }

            val byte = buffer[position++].toInt() and 0xFF
            if (partial == null) {
                if (byte == Slip.END) {
                    partial = ByteArrayOutputStream()
                }
                continue
            }

            if (escaped) {
                escaped = false
                when (byte) {
                    Slip.ESC_END -> partial.write(Slip.END)
                    Slip.ESC_ESC -> partial.write(Slip.ESC)
                    else -> throw EspException("非法的 SLIP 转义序列：0xDB 0x%02X".format(byte))
                }
                continue
            }

            when (byte) {
                Slip.ESC -> escaped = true
                Slip.END -> {
                    val packet = partial.toByteArray()
                    // An empty frame is line noise, not a command response.
                    if (packet.isNotEmpty()) return packet
                    partial = ByteArrayOutputStream()
                }

                else -> partial.write(byte)
            }
        }
    }
}
