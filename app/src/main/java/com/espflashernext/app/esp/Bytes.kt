package com.espflashernext.app.esp

import java.security.MessageDigest

/** Little-endian helpers for the ESP serial protocol. */
internal fun le32(vararg values: Int): ByteArray {
    val out = ByteArray(values.size * 4)
    values.forEachIndexed { index, value ->
        putLe32(out, index * 4, value)
    }
    return out
}

internal fun putLe32(target: ByteArray, offset: Int, value: Int) {
    target[offset] = (value and 0xFF).toByte()
    target[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    target[offset + 2] = ((value ushr 16) and 0xFF).toByte()
    target[offset + 3] = ((value ushr 24) and 0xFF).toByte()
}

internal fun readLe32(data: ByteArray, offset: Int): Long {
    if (offset + 4 > data.size) return 0
    return (data[offset].toLong() and 0xFF) or
        ((data[offset + 1].toLong() and 0xFF) shl 8) or
        ((data[offset + 2].toLong() and 0xFF) shl 16) or
        ((data[offset + 3].toLong() and 0xFF) shl 24)
}

internal fun readLe16(data: ByteArray, offset: Int): Int {
    if (offset + 2 > data.size) return 0
    return (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)
}

internal fun roundUp(value: Int, alignment: Int): Int =
    ((value + alignment - 1) / alignment) * alignment

internal fun ByteArray.toHex(): String {
    val digits = "0123456789abcdef"
    val out = StringBuilder(size * 2)
    for (byte in this) {
        val value = byte.toInt() and 0xFF
        out.append(digits[value ushr 4])
        out.append(digits[value and 0x0F])
    }
    return out.toString()
}

internal fun md5Hex(data: ByteArray): String =
    MessageDigest.getInstance("MD5").digest(data).toHex()
