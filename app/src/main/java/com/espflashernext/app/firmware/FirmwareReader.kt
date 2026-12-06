package com.espflashernext.app.firmware

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.espflashernext.app.esp.FlashImage
import java.io.IOException
import java.util.Locale

data class FirmwareFile(
    val id: String,
    val name: String,
    val data: ByteArray,
    val offset: Long,
) {
    val size: Int get() = data.size

    fun toFlashImage(): FlashImage = FlashImage(
        name = name,
        offset = offset,
        data = data,
    )
}

object OffsetParser {
    private val offsetInName = Regex("(?i)0x([0-9a-f]{1,8})")

    fun fromFilename(name: String): Long {
        val match = offsetInName.find(name) ?: return 0L
        return match.groupValues[1].toLongOrNull(16) ?: 0L
    }

    /** Parses a user-entered hexadecimal offset. Returns null for malformed input. */
    fun parse(text: String): Long? {
        val value = text.trim()
            .removePrefix("0x")
            .removePrefix("0X")
            .replace("_", "")
        if (value.isEmpty()) return null
        return value.toLongOrNull(16)?.takeIf { it in 0L..0xFFFFFFFFL }
    }

    fun format(offset: Long): String = "0x%X".format(Locale.US, offset)
}

class FirmwareReader(private val contentResolver: ContentResolver) {
    companion object {
        const val MAX_FIRMWARE_BYTES = 32 * 1024 * 1024
    }

    fun read(uri: Uri): FirmwareFile {
        val name = queryDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "firmware.bin"

        val data = contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes()
        } ?: throw IOException("无法读取文件：$name")

        if (data.isEmpty()) throw IOException("$name 是空文件")
        if (data.size > MAX_FIRMWARE_BYTES) {
            throw IOException("$name 超过 32 MB，ESP32 的 Flash 容量通常不足以容纳该文件")
        }

        return FirmwareFile(
            id = java.util.UUID.randomUUID().toString(),
            name = name,
            data = data,
            offset = OffsetParser.fromFilename(name),
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
