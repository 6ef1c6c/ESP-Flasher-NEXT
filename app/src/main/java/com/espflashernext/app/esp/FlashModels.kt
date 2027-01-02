package com.espflashernext.app.esp

/** One firmware image and the flash offset it should be written to. */
data class FlashImage(
    val name: String,
    val offset: Long,
    val data: ByteArray,
)

data class FlashOptions(
    val baudRate: Int = 921_600,
    val verify: Boolean = true,
)

data class FlashProgress(
    val stage: String,
    val currentBytes: Long,
    val totalBytes: Long,
    val percent: Float,
    val detail: String = "",
)

/** Information read from the connected chip over the ROM loader. */
data class ChipInfo(
    val chipName: String,
    val chipId: Int,
    val mac: String?,
    val flashId: Long?,
    val flashSize: Long?,
)

enum class ResetMode {
    DEFAULT,
    USB_RESET,
    NO_RESET,
}
