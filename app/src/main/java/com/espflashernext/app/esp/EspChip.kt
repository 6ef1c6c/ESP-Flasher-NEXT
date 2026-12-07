package com.espflashernext.app.esp

/** Static metadata for one Espressif SoC. */
data class EspChip(
    val name: String,
    val chipId: Int,
    val magic: Long? = null,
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
        private val ESP32 = EspChip("ESP32", 0, 0x00F01D83L, extendedFlashParams = false)
        private val ESP32_S2 = EspChip("ESP32-S2", 2, 0x000007C6L)
        private val ESP32_S3 = EspChip("ESP32-S3", 9)
        private val ESP32_C2 = EspChip("ESP32-C2", 12)
        private val ESP32_C3 = EspChip("ESP32-C3", 5)
        private val ESP32_C5 = EspChip("ESP32-C5", 23)
        private val ESP32_C6 = EspChip("ESP32-C6", 13)
        private val ESP32_C61 = EspChip("ESP32-C61", 20)
        private val ESP32_H2 = EspChip("ESP32-H2", 16)
        private val ESP32_H21 = EspChip("ESP32-H21", 25)
        private val ESP32_P4 = EspChip("ESP32-P4", 18)
        private val ESP32_S31 = EspChip("ESP32-S31", 32)

        private val all = listOf(
            ESP8266, ESP32, ESP32_S2, ESP32_S3, ESP32_C2, ESP32_C3, ESP32_C5,
            ESP32_C6, ESP32_C61, ESP32_H2, ESP32_H21, ESP32_P4, ESP32_S31,
        )

        fun byId(id: Int): EspChip? = all.firstOrNull { it.chipId == id }

        fun byMagic(magic: Long): EspChip? = all.firstOrNull { it.magic == magic }
    }
}
