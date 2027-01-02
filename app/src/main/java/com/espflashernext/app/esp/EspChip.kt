package com.espflashernext.app.esp

/** Register layout for issuing raw SPI flash commands through the chip's SPI controller. */
data class SpiConfig(
    val base: Long,
    val usrOffs: Long = 0x18,
    val usr2Offs: Long = 0x20,
    val misoDlenOffs: Long = 0x28,
    val w0Offs: Long = 0x58,
)

/** Static metadata for one Espressif SoC. */
data class EspChip(
    val name: String,
    val chipId: Int,
    val magic: Long? = null,
    val supportsMd5: Boolean = true,
    val supportsBaudChange: Boolean = true,
    val extendedFlashParams: Boolean = true,
    val macEfuseReg: Long? = null,
    val spiConfig: SpiConfig? = null,
) {
    companion object {
        private val ESP32 = EspChip(
            name = "ESP32",
            chipId = 0,
            magic = 0x00F01D83L,
            extendedFlashParams = false,
            spiConfig = SpiConfig(
                base = 0x3FF42000L,
                usrOffs = 0x1CL,
                usr2Offs = 0x24L,
                misoDlenOffs = 0x2CL,
                w0Offs = 0x80L,
            ),
        )
        private val ESP32_S2 = EspChip(
            name = "ESP32-S2",
            chipId = 2,
            magic = 0x000007C6L,
            macEfuseReg = 0x3F41A044L,
            spiConfig = SpiConfig(base = 0x3F402000L),
        )
        private val ESP32_S3 = EspChip(
            name = "ESP32-S3",
            chipId = 9,
            macEfuseReg = 0x60007044L,
            spiConfig = SpiConfig(base = 0x60002000L),
        )
        private val ESP32_C2 = EspChip(
            name = "ESP32-C2",
            chipId = 12,
            macEfuseReg = 0x60008840L,
            spiConfig = SpiConfig(base = 0x60002000L),
        )
        private val ESP32_C3 = EspChip(
            name = "ESP32-C3",
            chipId = 5,
            macEfuseReg = 0x60008844L,
            spiConfig = SpiConfig(base = 0x60002000L),
        )
        private val ESP32_C5 = EspChip(
            name = "ESP32-C5",
            chipId = 23,
            macEfuseReg = 0x600B4844L,
            spiConfig = SpiConfig(base = 0x60003000L),
        )
        private val ESP32_C6 = EspChip(
            name = "ESP32-C6",
            chipId = 13,
            macEfuseReg = 0x600B0844L,
            spiConfig = SpiConfig(base = 0x60003000L),
        )
        private val ESP32_C61 = EspChip(
            name = "ESP32-C61",
            chipId = 20,
            macEfuseReg = 0x600B4844L,
            spiConfig = SpiConfig(base = 0x60003000L),
        )
        private val ESP32_H2 = EspChip(
            name = "ESP32-H2",
            chipId = 16,
            macEfuseReg = 0x600B0844L,
            spiConfig = SpiConfig(base = 0x60003000L),
        )
        private val ESP32_H21 = EspChip(
            name = "ESP32-H21",
            chipId = 25,
            macEfuseReg = 0x600B4044L,
            spiConfig = SpiConfig(base = 0x60003000L),
        )
        private val ESP32_P4 = EspChip(
            name = "ESP32-P4",
            chipId = 18,
            macEfuseReg = 0x5012D044L,
            spiConfig = SpiConfig(base = 0x5008D000L),
        )
        private val ESP32_S31 = EspChip(
            name = "ESP32-S31",
            chipId = 32,
            macEfuseReg = 0x20715050L,
            spiConfig = SpiConfig(base = 0x20501000L),
        )

        private val all = listOf(
            ESP32, ESP32_S2, ESP32_S3, ESP32_C2, ESP32_C3, ESP32_C5,
            ESP32_C6, ESP32_C61, ESP32_H2, ESP32_H21, ESP32_P4, ESP32_S31,
        )

        fun byId(id: Int): EspChip? = all.firstOrNull { it.chipId == id }

        fun byMagic(magic: Long): EspChip? = all.firstOrNull { it.magic == magic }
    }
}
