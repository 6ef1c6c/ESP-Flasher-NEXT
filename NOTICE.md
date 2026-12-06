# Third-party notices

ESP Flasher NEXT is licensed under the GNU Affero General Public License v3.0. The original
`LICENSE` file is part of the repository and must not be modified.

This project uses or references the following third-party work:

## Runtime dependencies

- **Miuix** — Apache License 2.0
  - https://github.com/compose-miuix-ui/miuix
  - UI components and theme in `top.yukonga.miuix.kmp:miuix-ui-android`.
  - License text: [third_party/miuix-LICENSE](third_party/miuix-LICENSE).

- **usb-serial-for-android** — MIT License
  - https://github.com/mik3y/usb-serial-for-android
  - USB host serial drivers used by the Android transport.
  - License text: [third_party/usb-serial-for-android-LICENSE.txt](third_party/usb-serial-for-android-LICENSE.txt).

- **AndroidX / Jetpack Compose** — Apache License 2.0
  - https://developer.android.com/jetpack

- **Kotlin / kotlinx.coroutines** — Apache License 2.0
  - https://kotlinlang.org

## Protocol references

- **esptool** — GNU General Public License v2.0
  - https://github.com/espressif/esptool
  - The SLIP framing and ROM download command behaviour are based on Espressif's public protocol
    documentation and behaviour of this tool.

- **esp-serial-flasher** — Apache License 2.0
  - https://github.com/espressif/esp-serial-flasher
  - Used as a cross-reference for chip detection, SPI attach and flash command parameters.

- **esp-flasher-stub** — Apache License 2.0 / MIT (dual licensed)
  - https://github.com/espressif/esp-flasher-stub
  - Not bundled yet. It is intended to be used when stub upload support is added.

No Espressif binary blobs are currently included in this repository.
