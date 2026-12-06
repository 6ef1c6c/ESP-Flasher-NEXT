# ESP Flasher NEXT

https://github.com/6ef1c6c/ESP-Flasher-NEXT

给 Android 手机用的 ESP32 系列开发板刷写工具。插上 USB OTG 线，选择 `.bin` 固件，即可在手机上完成写入和校验，不需要电脑，也不需要 root。

> 当前状态：工程骨架与首版代码已建立，**尚未安装 Android SDK，因此还没有编译过 APK**。协议实现需要在真机上验证。

## 技术路线

- 纯 Kotlin + Jetpack Compose
- UI 使用 [Miuix](https://github.com/compose-miuix-ui/miuix)（小米 HyperOS 风格）
- USB 转串口使用 [usb-serial-for-android](https://github.com/mik3y/usb-serial-for-android)
- 刷写协议：基于 Espressif esptool 的公开 ROM 下载协议，用 Kotlin 实现 SLIP 分帧、命令/响应、Flash 写入和芯片端 MD5
- 首版走 ROM loader，不向芯片 RAM 上传 stub，因此实现更简单，但速度受串口限制

## 首版功能

- USB OTG 设备扫描与运行时权限
- 支持 CDC-ACM（含 ESP32-S3/C3/C6 等原生 USB）、CH340、CP210x、FTDI、PL2303
- 自动进入下载模式（DTR/RTS），失败时提示手动按住 BOOT
- 芯片识别：ESP32、ESP32-S2、ESP32-S3、ESP32-C2、ESP32-C3、ESP32-C5、ESP32-C6、ESP32-C61、ESP32-H2、ESP32-H21、ESP32-P4、ESP32-S31，以及有限的 ESP8266 支持
- 多文件写入，偏移可编辑；文件名中的 `0x10000` 会自动识别为偏移
- 刷写进度、取消、芯片端 MD5 校验、结束重启
- 日志面板

## 构建

需要 JDK 17+、Android SDK（compileSdk 36）和 Android 构建工具。当前机器只有 JDK，没有 Android SDK，所以还没有执行构建。

```bash
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew :app:assembleDebug
```

如果 `./gradlew` 无法下载 Gradle，可以把 `gradle/wrapper/gradle-wrapper.properties` 里的
`distributionUrl` 换成可达的 Gradle 8.14.3 镜像，或使用本机已安装的 Gradle 8.14.x。

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

首次安装 SDK 时至少需要：

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

## 使用

1. 用 USB OTG 转接头把开发板接到手机。
2. 打开 App，扫描并授权 USB 设备。
3. 连接成功后选择 `.bin` 文件，按需修改偏移。
4. 点击“开始刷写”。完成后开发板会自动重启。

没有自动复位电路的开发板，请在点击连接前按住 BOOT，再点按 RESET，然后松开 BOOT。

## 目录

```
app/src/main/java/com/espflashernext/app/
├── esp/        SLIP、ROM 协议、芯片定义、MD5
├── firmware/   文件读取与偏移解析
├── usb/        USB 串口传输与设备枚举
├── ui/         Miuix 界面与 ViewModel
└── MainActivity.kt
```

## 已知限制

- 还没有上传 flasher stub：不支持压缩写入、整片擦除、快速读取，写入速度比 esptool 慢。
- 还没有串口监视器、Flash 读取/擦除、ESP-IDF zip/manifest 导入。
- 921600 波特率依赖 USB 转串口质量；不稳定时请选 115200 或 460800。
- 刷写期间请保持 App 在前台；首版没有使用前台服务保活。
- 真机兼容性尚未验证；不同厂商的 USB-UART 驱动和自动复位时序可能需要调整。

## 许可证

项目使用 **GNU Affero General Public License v3.0**，见 [LICENSE](LICENSE)。

`LICENSE` 是只读文件，任何时间都不得修改。仓库提供了校验脚本：

```bash
./scripts/check-license.sh
```

第三方组件和协议参考见 [NOTICE.md](NOTICE.md)。
