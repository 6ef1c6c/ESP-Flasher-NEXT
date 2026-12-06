package com.espflashernext.app.usb

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialProber

data class UsbDeviceInfo(
    val device: UsbDevice,
    val displayName: String,
    val vendorId: Int,
    val productId: Int,
    val driverName: String,
    val hasPermission: Boolean,
) {
    val id: Int get() = device.deviceId
    val vidPid: String get() = "%04X:%04X".format(vendorId, productId)
}

object UsbDeviceRepository {
    fun list(usbManager: UsbManager): List<UsbDeviceInfo> {
        val prober = UsbSerialProber.getDefaultProber()
        return usbManager.deviceList.values.mapNotNull { device ->
            val driver = runCatching { prober.probeDevice(device) }.getOrNull()
                ?: return@mapNotNull null
            val name = runCatching { device.productName }.getOrNull()
                ?: runCatching { device.manufacturerName }.getOrNull()
                ?: "USB 串口设备"
            UsbDeviceInfo(
                device = device,
                displayName = name,
                vendorId = device.vendorId,
                productId = device.productId,
                driverName = driver.javaClass.simpleName.removeSuffix("Driver"),
                hasPermission = usbManager.hasPermission(device),
            )
        }.sortedWith(compareBy({ it.displayName }, { it.vidPid }))
    }
}

object UsbActions {
    const val ACTION_USB_PERMISSION = "com.espflashernext.app.action.USB_PERMISSION"
}
