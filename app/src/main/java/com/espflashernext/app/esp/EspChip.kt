package com.espflashernext.app.esp

/**
 * Static information about one Espressif SoC.
 *
 * The IDs follow esptool's image chip IDs. The magic values are the values returned by
 * CHIP_DETECT_MAGIC_REG_ADDR and are only used by the older chips (ESP8266/ESP32/ESP32-S2),
 * because the newer ROMs expose their chip id through GET_SECURITY_INFO instead.
 */
data class EspChip(
    val name: String,
    val chipId: Int,
    val magic: Long? = null,
    val usbJtagSupport: Boolean = false,
    val supportsMd5: Boolean = true,
    val supportsBaudChange: Boolean = true,
    val extendedFlashParams: Boolean = true,
) {
    companion object {
        val ESP8266 = EspChip(
            name = "ESP8266",
            chipId = -1,
            magic = 0xFFF0C101L,
            supportsMd5 = false,
            supportsBaudChange = false,
            extendedFlashParams = false,
        )

        val ESP32 = EspChip(
            name = "ESP32",
            chipId = 0,
            magic = 0x00F01D83L,
            extendedFlashParams = false,
        )

        val ESP32_S2 = EspChip(
            name = "ESP32-S2",
            chipId = 2,
            magic = 0x000007C6L,
        )

        val ESP32_S3 = EspChip(
            name = "ESP32-S3",
            chipId = 9,
            usbJtagSupport = true,
        )

        val ESP32_C3 = EspChip(
            name = "ESP32-C3",
            chipId = 5,
            usbJtagSupport = true,
        )

        val ESP32_C2 = EspChip(
            name = "ESP32-C2",
            chipId = 12,
        )

        val ESP32_C6 = EspChip(
            name = "ESP32-C6",
            chipId = 13,
            usbJtagSupport = true,
        )

        val ESP32_C5 = EspChip(
            name = "ESP32-C5",
            chipId = 23,
            usbJtagSupport = true,
        )

        val ESP32_C61 = EspChip(
            name = "ESP32-C61",
            chipId = 20,
            usbJtagSupport = true,
        )

        val ESP32_H2 = EspChip(
            name = "ESP32-H2",
            chipId = 16,
            usbJtagSupport = true,
        )

        val ESP32_H21 = EspChip(
            name = "ESP32-H21",
            chipId = 25,
            usbJtagSupport = true,
        )

        val ESP32_P4 = EspChip(
            name = "ESP32-P4",
            chipId = 18,
            usbJtagSupport = true,
        )

        val ESP32_S31 = EspChip(
            name = "ESP32-S31",
            chipId = 32,
            usbJtagSupport = true,
        )

        val all: List<EspChip> = listOf(
            ESP8266,
            ESP32,
            ESP32_S2,
            ESP32_S3,
            ESP32_C2,
            ESP32_C3,
            ESP32_C5,
            ESP32_C6,
            ESP32_C61,
            ESP32_H2,
            ESP32_H21,
            ESP32_P4,
            ESP32_S31,
        )

        fun byId(id: Int): EspChip? = all.firstOrNull { it.chipId == id }

        fun byMagic(magic: Long): EspChip? = all.firstOrNull { it.magic == magic }
    }
}
