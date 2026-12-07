package com.espflashernext.app.esp

import java.util.Locale

/**
 * ESP ROM bootloader client, based on Espressif's public esptool serial protocol.
 *
 * The implementation intentionally uses the ROM loader only. The ROM supports writing, erasing and
 * (on the ESP32 family) MD5 verification, so the first version does not need to upload the flasher
 * stub to RAM. A stub can be added later for compressed writes and faster block transfers.
 */
class EspFlasher(
    private val transport: SerialTransport,
    private val logger: (String) -> Unit = {},
) {
    companion object {
        const val ESP_FLASH_BEGIN = 0x02
        const val ESP_FLASH_DATA = 0x03
        const val ESP_FLASH_END = 0x04
        const val ESP_MEM_BEGIN = 0x05
        const val ESP_MEM_END = 0x06
        const val ESP_MEM_DATA = 0x07
        const val ESP_SYNC = 0x08
        const val ESP_WRITE_REG = 0x09
        const val ESP_READ_REG = 0x0A
        const val ESP_SPI_SET_PARAMS = 0x0B
        const val ESP_SPI_ATTACH = 0x0D
        const val ESP_READ_FLASH_SLOW = 0x0E
        const val ESP_CHANGE_BAUDRATE = 0x0F
        const val ESP_SPI_FLASH_MD5 = 0x13
        const val ESP_GET_SECURITY_INFO = 0x14

        const val ESP_CHECKSUM_MAGIC = 0xEF
        const val CHIP_DETECT_MAGIC_REG_ADDR = 0x40001000L

        const val DEFAULT_TIMEOUT_MS = 3_000
        const val SYNC_TIMEOUT_MS = 120
        const val MAX_TIMEOUT_MS = 240_000
        const val ERASE_TIMEOUT_PER_MB_MS = 40_000
        const val MD5_TIMEOUT_PER_MB_MS = 8_000

        const val FLASH_WRITE_SIZE_ROM = 0x400
        const val FLASH_SECTOR_SIZE = 0x1000
        const val FLASH_BLOCK_SIZE = 0x10000
        const val FLASH_PAGE_SIZE = 0x100
        const val MAX_IMAGE_END = 32L * 1024 * 1024
    }

    @Volatile
    private var cancelled = false

    private val slip = SlipReader(transport)

    var chip: EspChip? = null
        private set

    val baudRate: Int get() = transport.baudRate

    fun cancel() {
        cancelled = true
    }

    fun close() {
        try {
            transport.close()
        } catch (_: Exception) {
            // Closing is best effort.
        }
    }

    fun connect(resetMode: ResetMode = ResetMode.DEFAULT, attempts: Int = 7): EspChip {
        logger("正在连接 ESP 下载模式…")
        var lastError: Exception? = null

        for (attempt in 0 until attempts) {
            checkCancelled()
            var synced = false
            try {
                transport.purgeInput()
                if (resetMode != ResetMode.NO_RESET) {
                    if (transport.isUsbJtag || resetMode == ResetMode.USB_RESET) {
                        usbJtagReset()
                    } else {
                        // Slower reset delay on the second attempt helps some USB-UART bridges.
                        classicReset(if (attempt % 2 == 0) 50L else 550L)
                    }
                }
                sleep(120)
                if (!trySync()) {
                    throw EspTimeoutException("芯片没有响应同步请求")
                }
                synced = true

                val detected = detectChip()
                chip = detected
                logger("已识别芯片：${detected.name}")
                return detected
            } catch (e: EspCancelledException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (synced) {
                    // The link works, but the chip is unsupported. Repeating the reset won't help.
                    throw e
                }
                logger("连接尝试 ${attempt + 1} 失败：${e.message ?: e.javaClass.simpleName}")
                sleep(80)
            }
        }

        throw EspException(
            "连接失败：${lastError?.message ?: "未知错误"}\n" +
                "请确认开发板已通过 OTG 连接；如果没有自动复位电路，请按住 BOOT 再点按 RESET。",
            lastError,
        )
    }

    /**
     * Writes every image, verifies each one with the chip-side MD5 when supported, then reboots.
     * All callbacks are invoked on the calling (background) thread.
     */
    fun flash(
        images: List<FlashImage>,
        options: FlashOptions = FlashOptions(),
        onProgress: (FlashProgress) -> Unit = {},
    ) {
        val target = chip ?: throw EspException("设备尚未连接")
        validateImages(images)

        if (options.baudRate != transport.baudRate &&
            target.supportsBaudChange &&
            !transport.isUsbJtag
        ) {
            changeBaud(options.baudRate)
        }

        configureFlash(target, images)

        val total = images.sumOf { it.data.size.toLong() }
        var written = 0L
        onProgress(FlashProgress("准备写入", 0, total, 0f))

        for (image in images) {
            checkCancelled()
            writeImage(target, image, options.verify, written, total, onProgress)
            written += image.data.size
            onProgress(
                FlashProgress(
                    stage = "已写入 ${image.name}",
                    currentBytes = written,
                    totalBytes = total,
                    percent = ratio(written, total),
                ),
            )
        }

        onProgress(FlashProgress("正在重启设备", total, total, 1f))
        reboot()
        logger("刷写完成")
    }

    // ------------------------------------------------------------------ chip detection

    private fun detectChip(): EspChip {
        val securityId = readSecurityChipId()
        if (securityId != null) {
            EspChip.byId(securityId)?.let { return it }
            throw EspException("不支持的芯片 ID：$securityId（可能是较新的芯片或预生产版本）")
        }

        val magic = readMagic()
        if (magic != null) {
            EspChip.byMagic(magic)?.let { return it }
            throw EspException("不支持的芯片 magic：0x%08X".format(Locale.US, magic))
        }

        throw EspException("无法识别芯片：设备没有返回芯片 ID 或 magic")
    }

    private fun readSecurityChipId(): Int? {
        return try {
            val response = command(
                op = ESP_GET_SECURITY_INFO,
                timeoutMs = 1_200,
                respDataLen = 20,
            )
            if (response.data.size >= 16) {
                readLe32(response.data, 12).toInt()
            } else {
                null
            }
        } catch (e: EspCancelledException) {
            throw e
        } catch (_: EspException) {
            null
        }
    }

    private fun readMagic(): Long? {
        return try {
            val response = command(
                op = ESP_READ_REG,
                data = le32(CHIP_DETECT_MAGIC_REG_ADDR.toInt()),
                timeoutMs = 1_200,
            )
            response.value and 0xFFFFFFFFL
        } catch (e: EspCancelledException) {
            throw e
        } catch (_: EspException) {
            null
        }
    }

    // ------------------------------------------------------------------ flash operations

    private fun configureFlash(target: EspChip, images: List<FlashImage>) {
        if (target.name == EspChip.ESP8266.name) {
            // ESP8266's ROM uses FLASH_BEGIN(0, 0) as the "attach flash" operation.
            flashBegin(0, 0, 0, FLASH_WRITE_SIZE_ROM)
            return
        }

        logger("配置 SPI Flash…")
        command(
            op = ESP_SPI_ATTACH,
            data = ByteArray(8),
            timeoutMs = DEFAULT_TIMEOUT_MS,
        )

        val maxEnd = images.maxOf { it.offset + it.data.size }
        val flashSize = maxOf(
            4 * 1024 * 1024,
            roundUp(maxEnd.toInt(), 1024 * 1024),
        )
        command(
            op = ESP_SPI_SET_PARAMS,
            data = le32(
                0,
                flashSize,
                FLASH_BLOCK_SIZE,
                FLASH_SECTOR_SIZE,
                FLASH_PAGE_SIZE,
                0xFFFF,
            ),
            timeoutMs = DEFAULT_TIMEOUT_MS,
        )
    }

    private fun writeImage(
        target: EspChip,
        image: FlashImage,
        verify: Boolean,
        baseWritten: Long,
        totalBytes: Long,
        onProgress: (FlashProgress) -> Unit,
    ) {
        logger(
            "写入 ${image.name} @ 0x%08X（%d 字节）".format(
                Locale.US,
                image.offset,
                image.data.size,
            ),
        )

        val blockSize = FLASH_WRITE_SIZE_ROM
        val paddedSize = roundUp(image.data.size, 4)
        val padded = ByteArray(paddedSize) { 0xFF.toByte() }
        image.data.copyInto(padded, 0, 0, image.data.size)

        val blocks = (paddedSize + blockSize - 1) / blockSize
        val eraseSize = roundUp(paddedSize, FLASH_SECTOR_SIZE)
        flashBegin(eraseSize.toLong(), image.offset, blocks, blockSize)

        for (sequence in 0 until blocks) {
            checkCancelled()
            val start = sequence * blockSize
            val end = minOf(start + blockSize, paddedSize)
            val block = padded.copyOfRange(start, end)
            flashData(block, sequence)

            val visibleBytes = baseWritten + minOf(end, image.data.size)
            onProgress(
                FlashProgress(
                    stage = "写入 ${image.name}",
                    currentBytes = visibleBytes,
                    totalBytes = totalBytes,
                    percent = ratio(visibleBytes, totalBytes),
                    detail = "块 ${sequence + 1}/$blocks",
                ),
            )
        }

        // Leave the ROM in download mode while the MD5 is calculated.
        flashEnd(stayInBootloader = true)

        if (verify) {
            if (!target.supportsMd5) {
                logger("${target.name} 的 ROM 不支持芯片端 MD5，已跳过校验")
            } else {
                onProgress(
                    FlashProgress(
                        stage = "校验 ${image.name}",
                        currentBytes = baseWritten + image.data.size,
                        totalBytes = totalBytes,
                        percent = ratio(baseWritten + image.data.size, totalBytes),
                    ),
                )
                val remote = flashMd5(image.offset, image.data.size)
                val local = md5Hex(image.data)
                if (!remote.equals(local, ignoreCase = true)) {
                    throw EspException(
                        "MD5 校验失败：${image.name}\n设备返回 $remote\n文件应为 $local",
                    )
                }
                logger("${image.name} MD5 校验通过")
            }
        }
    }

    private fun flashBegin(size: Long, offset: Long, blocks: Int, blockSize: Int) {
        val base = le32(
            size.toInt(),
            blocks,
            blockSize,
            offset.toInt(),
        )
        val payload = if (chip?.extendedFlashParams != false) {
            base + le32(0)
        } else {
            base
        }
        command(
            op = ESP_FLASH_BEGIN,
            data = payload,
            timeoutMs = timeoutPerMb(ERASE_TIMEOUT_PER_MB_MS, size),
        )
    }

    private fun flashData(data: ByteArray, sequence: Int) {
        val payload = le32(data.size, sequence, 0, 0) + data
        var lastError: EspException? = null

        repeat(3) { attempt ->
            checkCancelled()
            try {
                command(
                    op = ESP_FLASH_DATA,
                    data = payload,
                    checksum = checksum(data),
                    timeoutMs = 5_000,
                )
                return
            } catch (e: EspCancelledException) {
                throw e
            } catch (e: EspException) {
                lastError = e
                if (attempt < 2) {
                    logger("第 ${sequence + 1} 块写入失败，重试…")
                    slip.reset()
                    sleep(40)
                }
            }
        }
        throw lastError ?: EspException("写入数据块 $sequence 失败")
    }

    private fun flashEnd(stayInBootloader: Boolean) {
        try {
            command(
                op = ESP_FLASH_END,
                data = le32(if (stayInBootloader) 1 else 0),
                timeoutMs = 3_000,
            )
        } catch (e: EspCancelledException) {
            throw e
        } catch (e: EspTimeoutException) {
            if (stayInBootloader) throw e
            logger("重启命令已发送，设备可能已经开始重启")
        }
    }

    private fun flashMd5(offset: Long, size: Int): String {
        val response = command(
            op = ESP_SPI_FLASH_MD5,
            data = le32(offset.toInt(), size, 0, 0),
            timeoutMs = timeoutPerMb(MD5_TIMEOUT_PER_MB_MS, size.toLong()),
            respDataLen = 32,
        )
        return String(response.data, Charsets.US_ASCII).trim().lowercase(Locale.US)
    }

    fun reboot(): Boolean {
        return try {
            flashBegin(0, 0, 0, FLASH_WRITE_SIZE_ROM)
            command(
                op = ESP_FLASH_END,
                data = le32(0),
                timeoutMs = 2_000,
            )
            true
        } catch (e: EspCancelledException) {
            throw e
        } catch (e: Exception) {
            logger("设备重启命令未确认：${e.message ?: e.javaClass.simpleName}")
            false
        }
    }

    private fun changeBaud(newBaudRate: Int) {
        val oldBaudRate = transport.baudRate
        logger("切换波特率到 $newBaudRate…")
        try {
            command(
                op = ESP_CHANGE_BAUDRATE,
                data = le32(newBaudRate, 0),
                timeoutMs = 2_000,
            )
            sleep(60)
            transport.setBaudRate(newBaudRate)
            sleep(60)
            slip.reset()
            logger("波特率已切换")
        } catch (e: EspCancelledException) {
            throw e
        } catch (e: Exception) {
            try {
                transport.setBaudRate(oldBaudRate)
                slip.reset()
            } catch (_: Exception) {
                // Ignore recovery errors; the original error is more useful.
            }
            throw EspException("无法切换到 $newBaudRate 波特率，请改选 115200 后重试", e)
        }
    }

    // ------------------------------------------------------------------ low level

    private class Response(val value: Long, val data: ByteArray)

    private fun trySync(): Boolean {
        val payload = byteArrayOf(0x07, 0x07, 0x12, 0x20) + ByteArray(32) { 0x55 }
        repeat(7) {
            try {
                command(
                    op = ESP_SYNC,
                    data = payload,
                    timeoutMs = SYNC_TIMEOUT_MS,
                )
                return true
            } catch (e: EspCancelledException) {
                throw e
            } catch (_: EspException) {
                // Retry; the ROM may still be booting.
            }
        }
        return false
    }

    private fun command(
        op: Int,
        data: ByteArray = ByteArray(0),
        checksum: Int = 0,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        respDataLen: Int = 0,
    ): Response {
        checkCancelled()

        val packet = ByteArray(8 + data.size)
        packet[0] = 0x00
        packet[1] = op.toByte()
        packet[2] = (data.size and 0xFF).toByte()
        packet[3] = ((data.size ushr 8) and 0xFF).toByte()
        putLe32(packet, 4, checksum)
        data.copyInto(packet, 8)

        transport.write(Slip.encode(packet))

        val deadline = System.nanoTime() + timeoutMs.coerceAtLeast(1) * 1_000_000L
        while (true) {
            checkCancelled()
            val remainingMs = ((deadline - System.nanoTime()) / 1_000_000L).toInt()
            if (remainingMs <= 0) {
                throw EspTimeoutException("等待命令 0x%02X 的响应超时".format(op))
            }

            val responsePacket = slip.readPacket(remainingMs)
            if (responsePacket.size < 8) continue
            if ((responsePacket[0].toInt() and 0xFF) != 0x01) continue
            val responseOp = responsePacket[1].toInt() and 0xFF
            if (responseOp != op) {
                // A late response from an earlier command. Keep waiting for ours.
                continue
            }

            val value = readLe32(responsePacket, 4)
            val body = responsePacket.copyOfRange(8, responsePacket.size)

            if (body.size < respDataLen + 2) {
                if (respDataLen == 0 && body.isEmpty()) {
                    return Response(value, ByteArray(0))
                }
                if (body.size >= 2 && respDataLen == 0) {
                    val status = readLe16(body, 0)
                    if (status != 0) {
                        throw EspCommandException(op, status, "命令 0x%02X 失败（状态 0x%04X）".format(op, status))
                    }
                    return Response(value, ByteArray(0))
                }
                throw EspException(
                    "命令 0x%02X 响应长度不足：需要 %d 字节数据，实际收到 %d 字节"
                        .format(op, respDataLen, body.size),
                )
            }

            val status = readLe16(body, respDataLen)
            if (status != 0) {
                throw EspCommandException(
                    op,
                    status,
                    "命令 0x%02X 失败（状态 0x%04X）".format(op, status),
                )
            }
            return Response(value, body.copyOfRange(0, respDataLen))
        }
    }

    private fun classicReset(delayMs: Long) {
        transport.setDtr(false)
        transport.setRts(true)
        sleep(100)
        transport.setDtr(true)
        transport.setRts(false)
        sleep(delayMs)
        transport.setDtr(false)
    }

    private fun usbJtagReset() {
        transport.setRts(false)
        transport.setDtr(false)
        sleep(100)
        transport.setDtr(true)
        transport.setRts(false)
        sleep(100)
        transport.setRts(true)
        transport.setDtr(false)
        transport.setRts(true)
        sleep(100)
        transport.setDtr(false)
        transport.setRts(false)
    }

    private fun validateImages(images: List<FlashImage>) {
        if (images.isEmpty()) throw EspException("请先添加至少一个固件文件")

        images.forEach { image ->
            if (image.data.isEmpty()) throw EspException("${image.name} 是空文件")
            if (image.offset < 0) throw EspException("${image.name} 的偏移不能为负数")
            if (image.offset + image.data.size > MAX_IMAGE_END) {
                throw EspException("${image.name} 超出了 32 MB 的 Flash 地址范围")
            }
        }

        val sorted = images.sortedBy { it.offset }
        for (index in 1 until sorted.size) {
            val previous = sorted[index - 1]
            val current = sorted[index]
            if (current.offset < previous.offset + previous.data.size) {
                throw EspException(
                    "固件地址范围重叠：${previous.name} 与 ${current.name}",
                )
            }
        }
    }

    private fun checksum(data: ByteArray): Int {
        var value = ESP_CHECKSUM_MAGIC
        for (byte in data) {
            value = value xor (byte.toInt() and 0xFF)
        }
        return value
    }

    private fun timeoutPerMb(millisecondsPerMb: Int, sizeBytes: Long): Int {
        val timeout = (millisecondsPerMb.toDouble() * sizeBytes / 1_000_000.0).toLong()
        return timeout.coerceIn(
            DEFAULT_TIMEOUT_MS.toLong(),
            MAX_TIMEOUT_MS.toLong(),
        ).toInt()
    }

    private fun ratio(current: Long, total: Long): Float {
        if (total <= 0) return 0f
        return (current.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    private fun checkCancelled() {
        if (cancelled) throw EspCancelledException()
    }

    private fun sleep(milliseconds: Long) {
        try {
            Thread.sleep(milliseconds)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw EspCancelledException()
        }
    }
}
