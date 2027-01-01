# ESP Flasher NEXT

![License](https://img.shields.io/badge/License-AGPL_v3-blue.svg)
![Language](https://img.shields.io/badge/Language-Kotlin-purple.svg)
![Platform](https://img.shields.io/badge/Platform-Android-green.svg)
![Target](https://img.shields.io/badge/Target-ESP32-red.svg)

本项目是为ESP32系列开发板所制作的工具箱,通过OTG连接开发板进行使用.

## 🔗 功能

### 固件烧录
- **基础刷写**:支持基础刷写固件功能与波特率选择.
- **校验与复位**:支持MD5校验,烧录完成后自动复位.
- **屏幕常亮**:刷写时保持屏幕常亮.

### 串口助手
- **波特率选择**:可自行选择串口波特率.
- **数据发送**:支持HEX发送,发送时自动追加CRLF.

### 日志功能
- **日志管理**:可在设置中复制全部日志或者清除日志.

- **上方所述的部分功能可在设置中开启或关闭**

## 🔗 下载与安装

- **稳定版**:从[Releases](https://github.com/6ef1c6c/ESP-Flasher-NEXT/releases)下载最新APK
- **最新构建**:在[Actions](https://github.com/6ef1c6c/ESP-Flasher-NEXT/actions)中打开最近一次成功运行,下载Artifacts里的APK压缩包

## 🔗 环境

- 语言:Kotlin
- 平台:Android
- 连接方式:OTG
- 目标芯片:ESP32系列

## 📄 License

本项目基于[GNU Affero General Public License v3.0](LICENSE)开源.

本项目的源代码完全公开,欢迎任何人审查,学习,修改和分发.

本项目仅供个人学习与交流使用,作者不对因使用本代码造成的任何直接或间接损失负责,请自行承担设备调试与操作风险.
