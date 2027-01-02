package com.espflashernext.app.esp

import java.util.Locale

/**
 * ESP ROM bootloader client using the ROM loader only (no flasher stub).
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
        const val ESP_RAM_BLOCK = 0x1800
        const val USB_OTG_BLOCK_SIZE = 0x800
        const val FLASH_SECTOR_SIZE = 0x1000
        const val FLASH_BLOCK_SIZE = 0x10000
        const val FLASH_PAGE_SIZE = 0x100
        const val MAX_IMAGE_END = 32L * 1024 * 1024
    }

    @Volatile
    private var cancelled = false

    private val slip = SlipReader(transport)

    @Volatile
    private var spiAttached = false

    var chip: EspChip? = null
        private set

    fun cancel() {
        cancelled = true
    }

    fun close() {
        spiAttached = false
        runCatching { transport.close() }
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

        if (options.baudRate != transport.baudRate) {
            if (target.supportsBaudChange && !transport.isUsbJtag) {
                changeBaud(options.baudRate)
            } else {
                logger("当前连接不支持切换波特率，保持 ${transport.baudRate}")
            }
        }

        configureFlash(images)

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

    private fun detectChip(): EspChip {
        val magic = readMagic()
        if (magic != null) {
            EspChip.byMagic(magic)?.let { return it }
        }

        val securityId = readSecurityChipId()
        if (securityId != null) {
            EspChip.byId(securityId)?.let { return it }
            throw EspException("不支持的芯片 ID：$securityId（可能是较新的芯片或预生产版本）")
        }

        if (magic != null) {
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
            readRegister(CHIP_DETECT_MAGIC_REG_ADDR)
        } catch (e: EspCancelledException) {
            throw e
        } catch (_: EspException) {
            null
        }
    }

    private fun readRegister(address: Long): Long {
        val response = command(
            op = ESP_READ_REG,
            data = le32(address.toInt()),
            timeoutMs = 1_200,
        )
        return response.value and 0xFFFFFFFFL
    }

    private fun writeRegister(
        address: Long,
        value: Long,
        mask: Long = 0xFFFFFFFFL,
        delayUs: Long = 0L,
    ) {
        command(
            op = ESP_WRITE_REG,
            data = le32(address.toInt(), value.toInt(), mask.toInt(), delayUs.toInt()),
            timeoutMs = DEFAULT_TIMEOUT_MS,
        )
    }

    private fun ensureFlashAttached() {
        if (spiAttached) return
        command(
            op = ESP_SPI_ATTACH,
            data = ByteArray(8),
            timeoutMs = DEFAULT_TIMEOUT_MS,
        )
        spiAttached = true
    }

    private fun setFlashParams(flashSize: Long) {
        command(
            op = ESP_SPI_SET_PARAMS,
            data = le32(
                0,
                flashSize.toInt(),
                FLASH_BLOCK_SIZE,
                FLASH_SECTOR_SIZE,
                FLASH_PAGE_SIZE,
                0xFFFF,
            ),
            timeoutMs = DEFAULT_TIMEOUT_MS,
        )
    }

    private fun configureFlash(images: List<FlashImage>) {
        logger("配置 SPI Flash…")
        ensureFlashAttached()
        val maxEnd = images.maxOf { it.offset + it.data.size }
        val flashSize = maxOf(
            4 * 1024 * 1024L,
            roundUp(maxEnd.toInt(), 1024 * 1024).toLong(),
        )
        setFlashParams(flashSize)
    }

    /** Reads chip model, eFuse MAC and SPI flash identification over the ROM loader. */
    fun readChipInfo(): ChipInfo {
        val target = chip ?: throw EspException("设备尚未连接")
        checkCancelled()
        val mac = try {
            readMacAddress(target)
        } catch (e: EspCancelledException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val flashId = try {
            ensureFlashAttached()
            readFlashId(target)
        } catch (e: EspCancelledException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return ChipInfo(
            chipName = target.name,
            chipId = target.chipId,
            mac = mac,
            flashId = flashId,
            flashSize = flashId?.let { flashSizeFromId(it) },
        )
    }

    /** Erases the entire SPI flash using the ROM loader; keeps the chip in download mode. */
    fun eraseChip(onStage: (String) -> Unit = {}) {
        val target = chip ?: throw EspException("设备尚未连接")
        checkCancelled()
        onStage("正在读取 Flash 信息…")
        ensureFlashAttached()
        val flashId = readFlashId(target)
        val flashSize = flashSizeFromId(flashId)
            ?: throw EspException("无法识别 Flash 容量（ID 0x%06X）".format(Locale.US, flashId))
        logger(
            "检测到 Flash：ID 0x%06X，容量 %d MB".format(
                Locale.US,
                flashId,
                flashSize / (1024 * 1024),
            ),
        )
        setFlashParams(flashSize)
        checkCancelled()
        onStage("正在擦除 ${flashSize / (1024 * 1024)} MB Flash…")
        val blocks = ((flashSize + FLASH_WRITE_SIZE_ROM - 1) / FLASH_WRITE_SIZE_ROM).toInt()
        flashBegin(flashSize, 0, blocks, FLASH_WRITE_SIZE_ROM)
        checkCancelled()
        // Reset the ROM flash-download state (zero data blocks pending) before leaving flash mode;
        // otherwise FLASH_END is rejected with a flash error after an erase-only FLASH_BEGIN.
        flashBegin(0, 0, 0, FLASH_WRITE_SIZE_ROM)
        checkCancelled()
        try {
            flashEnd(stayInBootloader = true)
        } catch (e: EspCancelledException) {
            throw e
        } catch (e: Exception) {
            logger("离开刷写模式未确认：${e.message ?: e.javaClass.simpleName}")
        }
        logger("Flash 已全部擦除，设备保持在下载模式")
    }

    /**
     * Loads the segments of a standard ESP application image into RAM and jumps to its entrypoint.
     * Nothing is written to flash. The image must be linked to run from RAM.
     */
    fun loadRam(imageData: ByteArray, onProgress: (FlashProgress) -> Unit = {}) {
        val target = chip ?: throw EspException("设备尚未连接")
        val image = parseRamImage(imageData)
        if (image.chipId != target.chipId) {
            logger(
                "警告：镜像芯片 ID ${image.chipId} 与当前芯片 ${target.chipId} 不一致，仍尝试加载",
            )
        }
        val blockSize = if (transport.isUsbJtag || transport.usbVendorId == 0x303A) {
            USB_OTG_BLOCK_SIZE
        } else {
            ESP_RAM_BLOCK
        }
        val total = image.segments.sumOf { it.data.size.toLong() }
        var written = 0L
        onProgress(FlashProgress("准备加载到内存", 0, total, 0f))
        for ((segmentIndex, segment) in image.segments.withIndex()) {
            checkCancelled()
            val size = segment.data.size
            val blocks = (size + blockSize - 1) / blockSize
            memBegin(size, blocks, blockSize, segment.address)
            var offset = 0
            var sequence = 0
            while (offset < size) {
                checkCancelled()
                val end = minOf(offset + blockSize, size)
                val chunk = segment.data.copyOfRange(offset, end)
                memBlock(chunk, sequence)
                val blockNumber = sequence + 1
                val blockAddress = segment.address + offset
                written += chunk.size
                offset = end
                sequence++
                onProgress(
                    FlashProgress(
                        stage = "加载到内存 · 段 ${segmentIndex + 1}/${image.segments.size}",
                        currentBytes = written,
                        totalBytes = total,
                        percent = ratio(written, total),
                        detail = "0x%08X · 块 %d/%d".format(
                            Locale.US,
                            blockAddress,
                            blockNumber,
                            blocks,
                        ),
                    ),
                )
            }
        }
        checkCancelled()
        onProgress(FlashProgress("正在跳转执行", total, total, 1f))
        memFinish(image.entrypoint)
        logger("已加载到内存，入口 0x%08X".format(Locale.US, image.entrypoint))
    }

    private data class RamSegment(val address: Long, val data: ByteArray)

    private data class RamImage(
        val segments: List<RamSegment>,
        val entrypoint: Long,
        val chipId: Int,
    )

    private fun parseRamImage(data: ByteArray): RamImage {
        if (data.size < 24) throw EspException("镜像文件过短，无法解析")
        if ((data[0].toInt() and 0xFF) != 0xE9) {
            throw EspException("不是有效的 ESP 固件镜像（缺少 0xE9 文件头）")
        }
        val segmentCount = data[1].toInt() and 0xFF
        if (segmentCount <= 0 || segmentCount > 16) {
            throw EspException("镜像段数量无效：$segmentCount")
        }
        val entrypoint = readLe32(data, 4)
        if (entrypoint == 0L) throw EspException("镜像缺少入口地址")
        val chipId = readLe16(data, 12)
        var position = 24
        val segments = mutableListOf<RamSegment>()
        repeat(segmentCount) {
            if (position + 8 > data.size) throw EspException("镜像段头不完整")
            val address = readLe32(data, position)
            val sizeLong = readLe32(data, position + 4)
            position += 8
            if (sizeLong <= 0L || sizeLong > MAX_IMAGE_END) {
                throw EspException("镜像段大小无效：$sizeLong")
            }
            val size = sizeLong.toInt()
            if (position + size > data.size) throw EspException("镜像段数据超出文件范围")
            val raw = data.copyOfRange(position, position + size)
            position += size
            val padded = if (raw.size % 4 == 0) {
                raw
            } else {
                raw.copyOf(raw.size + (4 - raw.size % 4))
            }
            segments += RamSegment(address, padded)
        }
        return RamImage(segments, entrypoint, chipId)
    }

    private fun memBegin(size: Int, blocks: Int, blockSize: Int, offset: Long) {
        command(
            op = ESP_MEM_BEGIN,
            data = le32(size, blocks, blockSize, offset.toInt()),
            timeoutMs = DEFAULT_TIMEOUT_MS,
        )
    }

    private fun memBlock(data: ByteArray, sequence: Int) {
        val payload = le32(data.size, sequence, 0, 0) + data
        var lastError: EspException? = null
        repeat(3) { attempt ->
            checkCancelled()
            try {
                command(
                    op = ESP_MEM_DATA,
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
                    logger("内存块 ${sequence + 1} 写入失败，重试…")
                    slip.reset()
                    sleep(40)
                }
            }
        }
        throw lastError ?: EspException("写入内存块 $sequence 失败")
    }

    private fun memFinish(entrypoint: Long) {
        try {
            command(
                op = ESP_MEM_END,
                data = le32(if (entrypoint == 0L) 1 else 0, entrypoint.toInt()),
                timeoutMs = 300,
            )
        } catch (e: EspCancelledException) {
            throw e
        } catch (_: EspException) {
            // The executed code may reset the UART before a response can be sent.
        }
    }

    private fun readMacAddress(target: EspChip): String {
        val bytes = if (target.name == "ESP32") {
            val word2 = readRegister(0x3FF5A008L)
            val word1 = readRegister(0x3FF5A004L)
            macFromWords(word2, word1)
        } else {
            val register = target.macEfuseReg
                ?: throw EspException("当前芯片不支持读取 MAC 地址")
            val mac0 = readRegister(register)
            val mac1 = readRegister(register + 4)
            macFromWords(mac1, mac0)
        }
        return bytes.joinToString(":") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
    }

    private fun macFromWords(first: Long, second: Long): ByteArray = byteArrayOf(
        ((first ushr 8) and 0xFF).toByte(),
        (first and 0xFF).toByte(),
        ((second ushr 24) and 0xFF).toByte(),
        ((second ushr 16) and 0xFF).toByte(),
        ((second ushr 8) and 0xFF).toByte(),
        (second and 0xFF).toByte(),
    )

    private fun readFlashId(target: EspChip): Long {
        val spi = target.spiConfig ?: throw EspException("当前芯片不支持读取 Flash ID")
        val base = spi.base
        val cmdReg = base
        val usrReg = base + spi.usrOffs
        val usr2Reg = base + spi.usr2Offs
        val misoDlenReg = base + spi.misoDlenOffs
        val w0Reg = base + spi.w0Offs
        val oldUsr = readRegister(usrReg)
        val oldUsr2 = readRegister(usr2Reg)
        try {
            // SPI_USR_COMMAND | SPI_USR_MISO, 24-bit reply, RDID (0x9F)
            writeRegister(misoDlenReg, 23L)
            writeRegister(usrReg, (1L shl 31) or (1L shl 28))
            writeRegister(usr2Reg, (7L shl 28) or 0x9FL)
            writeRegister(w0Reg, 0L)
            writeRegister(cmdReg, 1L shl 18)
            var done = false
            var trials = 10
            while (trials-- > 0) {
                if ((readRegister(cmdReg) and (1L shl 18)) == 0L) {
                    done = true
                    break
                }
            }
            if (!done) throw EspException("读取 Flash ID 超时")
            return readRegister(w0Reg) and 0xFFFFFFL
        } finally {
            runCatching { writeRegister(usrReg, oldUsr) }
            runCatching { writeRegister(usr2Reg, oldUsr2) }
        }
    }

    private fun flashSizeFromId(flashId: Long): Long? {
        val vendor = (flashId and 0xFF).toInt()
        val sizeId = if (vendor == 0x1F) {
            ((flashId ushr 8) and 0x1F).toInt()
        } else {
            ((flashId ushr 16) and 0xFF).toInt()
        }
        val kilobytes = if (vendor == 0x1F) {
            when (sizeId) {
                0x04 -> 512
                0x05 -> 1024
                0x06 -> 2048
                0x07 -> 4096
                0x08 -> 8192
                0x09 -> 16384
                else -> null
            }
        } else {
            when (sizeId) {
                0x12, 0x32 -> 256
                0x13, 0x33 -> 512
                0x14, 0x34 -> 1024
                0x15, 0x35 -> 2048
                0x16, 0x36 -> 4096
                0x17, 0x37 -> 8192
                0x18, 0x38 -> 16384
                0x19, 0x39 -> 32768
                0x1A, 0x3A, 0x20 -> 65536
                0x1B, 0x21 -> 131072
                0x1C, 0x22 -> 262144
                else -> null
            }
        }
        return kilobytes?.toLong()?.times(1024L)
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
        val paddedSize = roundUp(image.data.size, blockSize)
        val padded = ByteArray(paddedSize) { 0xFF.toByte() }
        image.data.copyInto(padded, 0, 0, image.data.size)

        val blocks = paddedSize / blockSize
        val eraseSize = roundUp(image.data.size, FLASH_SECTOR_SIZE).toLong()
        flashBegin(eraseSize, image.offset, blocks, blockSize)

        for (sequence in 0 until blocks) {
            checkCancelled()
            val start = sequence * blockSize
            val end = start + blockSize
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
