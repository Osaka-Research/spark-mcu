# Spark MCU

Turn an Android phone into a portable microcontroller workstation—compile Arduino sketches on-device, flash ESP8266 and ESP32-S3 boards over USB-OTG or Wi-Fi OTA, and drive motors, servos, and GPIO directly from your pocket without a laptop.

[![Release](https://img.shields.io/github/v/release/Osaka-Research/spark-mcu?label=Release)](https://github.com/Osaka-Research/spark-mcu/releases)
[![Android](https://img.shields.io/badge/Android-9%2B%20%28API%2028%29-3DDC84?logo=android&logoColor=white)](app/build.gradle.kts)
[![Targets](https://img.shields.io/badge/Targets-ESP8266%20%7C%20ESP32%20%7C%20ESP32--S3-E7352C?logo=espressif&logoColor=white)](firmware/platformio.ini)
[![MCP](https://img.shields.io/badge/Local%20MCP-127.0.0.1%3A8847-111111)](app/src/main/java/com/osakaresearch/spark/mcp/McpServer.kt)
[![GitHub Stars](https://img.shields.io/github/stars/Osaka-Research/spark-mcu?style=social)](https://github.com/Osaka-Research/spark-mcu/stargazers)

[Quick Start](#quick-start) · [Why Spark MCU](#why-spark-mcu) · [Features](#features) · [Supported Boards](#supported-boards) · [How It Works](#how-it-works) · [Protocol & MCP](#protocol--mcp-reference) · [Build & Tests](#build--tests)

```mermaid
flowchart LR
    User["Android Phone (Spark MCU App)"] -->|"On-Device GCC (arm64 PIE)"| Bin["firmware.bin"]
    User -->|"AI Tab / Local MCP (:8847)"| Agent["Build-Flash-Serial Loop"]
    Agent --> Bin
    Bin -->|"USB-OTG ROM Bootloader (CP2102 / CH340 / S3 JTAG)"| Board["ESP8266 / ESP32 / ESP32-S3"]
    Bin -->|"Wi-Fi HTTP OTA (POST :80/ota)"| Board
    User <-->|"mDNS _spark._tcp + WebSocket (:81 JSON)"| Board
    Board -->|"USB Serial / Live Telemetry"| Monitor["Monitor Tab & Agent Diagnostics"]
```

---

## Why Spark MCU

Field debugging robots, sensor nodes, and embedded prototypes usually means carrying a laptop just to tweak a pin number, recompile, and read serial logs. Spark MCU moves the entire compile-flash-monitor loop onto Android 9+ devices (`minSdk 28`).

| Capability | Spark MCU (Android) | Laptop IDE | Basic Serial Terminal Apps |
| --- | --- | --- | --- |
| **On-device Arduino compile** | Bundled ESP8266 GCC 10.3 + optional ESP32-S3 GCC 12.2 | Full desktop toolchain | None |
| **USB-OTG ROM flashing** | Native CP2102, CH340, ESP32-S3 USB-JTAG + 4-blob S3 flash | `esptool` / `pio` | Serial read/write only |
| **Wi-Fi discovery & OTA** | Zero-config `_spark._tcp` mDNS + `POST /ota` | Manual setup | None |
| **Live hardware control** | Dedicated Motor, Servo, GPIO, Analog Read, and JSON console | Custom scripts | Raw text only |
| **AI repair & local MCP** | Built-in ChatGPT agent loop + `127.0.0.1:8847/mcp` server | External tools | None |

---

## Features

- **Compile `.ino` sketches directly on your phone:** Bundles an Android `aarch64` Bionic cross-compiler for ESP8266 (`xtensa-lx106-elf`, GCC 10.3) and supports an optional ESP32-S3 compiler bundle (`xtensa-esp32s3-elf`, GCC 12.2) plus official Arduino Library Manager SHA-256 verified installs.
- **Flash over USB-OTG or Wi-Fi OTA:** Writes firmware via the ESP ROM serial bootloader (CP2102, CH340, or native ESP32-S3 USB Serial/JTAG with manual-boot fallback) or pushes updates over Wi-Fi to `http://<board>:80/ota`.
- **Single-session 4-image ESP32-S3 flashing:** Select a folder containing `bootloader.bin` (`0x0`), `partitions.bin` (`0x8000`), `boot_app0.bin` (`0xE000`), and `firmware.bin` (`0x10000`) to recover or provision an S3 board in one pass.
- **Zero-config Wi-Fi control & telemetry:** Companion firmware boots an onboarding AP (`spark-mcu-xxxx` at `192.168.4.1`), advertises `_spark._tcp` over mDNS, and streams JSON commands/events over WebSocket on port `81`.
- **On-phone AI engineering loop with explicit flash confirmation:** Connect a ChatGPT account in the **AI** tab to identify chips over ROM, edit sketches with revision-safe patches, compile, request user authorization before flashing, and inspect post-flash serial output (`OpenAI`, `Anthropic`, `MiniMax`, and custom OpenAI-compatible endpoints are supported for chat guidance).
- **Authenticated loopback MCP server:** Exposes Spark's device, compiler, flasher, and serial tools on `http://127.0.0.1:8847/mcp` (loopback-only, bearer token managed in the **Scan** tab) for local automation clients.

---

## Supported Boards

| Board | Companion Firmware | USB-OTG Connection | On-Phone Compile |
| --- | --- | --- | --- |
| **ESP8266 NodeMCU** (`nodemcuv2`) | Yes | CP2102 or CH340 USB serial | Yes (bundled `xtensa-lx106-elf`) |
| **ESP32-S3 DevKitC-1** (`esp32-s3-devkitc-1`) | Yes | Native USB Serial/JTAG or USB serial bridge | Yes (when optional S3 toolchain archive is included) |
| **ESP32 DevKit** (`esp32dev`) | Yes | Supported USB serial bridge | Precompiled `.bin` flashing only |

> [!NOTE]
> Requires Android 9 (API 28) or newer. USB-OTG flashing requires USB Host support on the Android device.

---

## Quick Start

### 1. Build and install the Android app

```sh
git clone https://github.com/Osaka-Research/spark-mcu.git
cd spark-mcu
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Prebuilt APKs are also published on [GitHub Releases](https://github.com/Osaka-Research/spark-mcu/releases).

### 2. Flash the companion firmware (optional for USB-only use)

If you want Wi-Fi discovery, live GPIO/motor/servo control, and Wi-Fi OTA, build and upload the PlatformIO firmware:

```sh
cd firmware
pio run -e nodemcuv2 -t upload          # ESP8266 NodeMCU
# pio run -e esp32dev -t upload         # ESP32 DevKit
# pio run -e esp32-s3-devkitc-1 -t upload # ESP32-S3 DevKitC-1
```

### 3. Connect and verify

1. On first boot, connect to the `spark-mcu-xxxx` Wi-Fi AP, open `http://192.168.4.1`, enter your Wi-Fi credentials, and let the board reboot.
2. Put your phone on the same Wi-Fi network, open the **Scan** tab (or connect over USB-OTG in **Firmware** / **Monitor**), and select the discovered board.
3. Open **Control** or **Monitor** and send a ping or inspect live `tick` events (`{"evt":"tick","uptime_ms":...,"heap":...}` every 5s).

---

## How It Works

The app is organized around five Jetpack Compose tabs (`AI`, `Scan`, `Control`, `Monitor`, `Firmware`) backed by a unified device/workspace layer:

1. **Workspace & Compiler (`compile/`):** Maintains the active `.ino` sketch with revision checks, resolves Arduino libraries, and runs Android-executable `lib*.so` compiler binaries extracted from `jniLibs/arm64-v8a` via `ProcessBuilder`.
2. **Transport Layer (`net/`):** Handles mDNS discovery (`_spark._tcp`), WebSocket JSON control (`:81`), HTTP multipart OTA (`:80/ota`), USB-OTG serial monitoring, and ESP ROM bootloader flashing.
3. **Agent & Local MCP (`ai/`, `mcp/`):** Shares the exact same `McpBridge` and `McpTools` implementation between the in-app **AI** tab and the local JSON-RPC 2.0 server (`127.0.0.1:8847/mcp`).

### Repository Layout

| Path | Contents |
| --- | --- |
| `app/` | Kotlin + Jetpack Compose Android app (`com.osakaresearch.spark`) |
| `firmware/` | PlatformIO Arduino companion firmware (`src/main.cpp`, `platformio.ini`) |
| `firmware/toolchain/` | Canadian-cross scripts building `aarch64-linux-android` PIE Xtensa toolchains |
| `.github/workflows/` | CI workflows for toolchain archives (`xtensa-toolchain.yml`) and S3 test binaries |
| `tools/` | `check_esp32_image.py` helper for validating ESP32 image headers |

---

## Protocol & MCP Reference

### WebSocket JSON Commands (Port `81`)

Commands and replies share a single WebSocket connection (`ws://<board-ip>:81`):

```json
{"cmd":"ping"}
{"cmd":"pin","pin":2,"mode":"out","value":1}
{"cmd":"read","pin":34}
{"cmd":"servo","pin":13,"angle":90}
{"cmd":"motor","left":120,"right":-80}
```

Example events returned by `firmware/src/main.cpp`:

```json
{"evt":"hello","host":"spark-mcu-a1b2","board":"esp32-s3"}
{"evt":"pong","uptime_ms":12438,"host":"spark-mcu-a1b2"}
{"evt":"read","pin":34,"value":2047}
{"evt":"tick","uptime_ms":15002,"heap":284120}
```

Default H-bridge motor pin mappings (configurable in `firmware/src/main.cpp`):

| Signal | ESP32 | ESP32-S3 | ESP8266 |
| --- | --- | --- | --- |
| `L_IN1 / L_IN2 / L_PWM` | `16 / 17 / 18` | `4 / 5 / 6` | `D1 / D2 / D5` |
| `R_IN1 / R_IN2 / R_PWM` | `19 / 21 / 22` | `7 / 15 / 16` | `D6 / D7 / D8` |

### Local MCP Server (`http://127.0.0.1:8847/mcp`)

While Spark MCU is running, local MCP clients can send JSON-RPC 2.0 `POST` requests (`initialize`, `tools/list`, `tools/call`, `ping`) with `Authorization: Bearer <token>` (copy or rotate the token from the **Scan** tab):

| Category | Exposed Tools |
| --- | --- |
| **Workspace & Build** | `get_workspace`, `write_sketch`, `edit_sketch`, `compile_workspace`, `compile_sketch`, `get_build` |
| **Libraries** | `list_libraries`, `install_library` |
| **USB & ROM Flash** | `list_devices`, `get_device_context`, `detect_chip`, `select_target`, `flash_firmware`, `flash_plan`, `reset_board` |
| **Serial Monitor** | `start_serial`, `set_serial_baud`, `stop_serial`, `capture_serial`, `read_serial_lines`, `write_serial` |
| **Wi-Fi Board & OTA** | `wifi_board_command`, `flash_wifi_firmware` |

### Gradle Toolchain Properties

Configured in `gradle.properties` or passed via `-P` on the command line:

| Property | Default (`gradle.properties`) | Description |
| --- | --- | --- |
| `spark.toolchain.githubRepo` | `Osaka-Research/spark-mcu` | GitHub repo hosting toolchain release tarballs |
| `spark.toolchain.releaseTag` | `toolchain-bootstrap-dev` | Release tag for the ESP8266 `xtensa-lx106-elf` archive |
| `spark.toolchain.asset` | `xtensa-lx106-elf-android-arm64.tar.xz` | Filename of the ESP8266 Android arm64 toolchain archive |
| `spark.toolchain.skipFetch` | `false` | Skip downloading when `jniLibs` or cache is already staged |
| `spark.s3.toolchain.releaseTag` | *(empty)* | Optional release tag for `xtensa-esp32s3-elf-android-arm64.tar.xz` |

---

## Build & Tests

### Include the optional ESP32-S3 on-phone compiler

Place `xtensa-esp32s3-elf-android-arm64.tar.xz` in `app/build/toolchain-cache/` or pass `-Pspark.s3.toolchain.releaseTag=<release-tag>` to download it from GitHub Releases:

```sh
./gradlew assembleDebug -Pspark.s3.toolchain.releaseTag=<release-tag>
```

All S3 binaries are verified during Gradle packaging (`verifyS3AndroidExecutable`) to ensure they are Android AArch64 PIE executables. See [firmware/toolchain/README.md](firmware/toolchain/README.md) for cross-compilation details.

### Run unit tests and debug build

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

If compiler binaries are already staged locally:

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug -Pspark.toolchain.skipFetch=true
```

---

## Contributing

Issues and pull requests are welcome. Check [firmware/toolchain/README.md](firmware/toolchain/README.md) before modifying cross-compiler packaging scripts, and run `./gradlew :app:testDebugUnitTest :app:assembleDebug` before submitting changes.

---

Spark MCU is developed by [Osaka Research](https://github.com/Osaka-Research). If this saved you from lugging a laptop to debug a microcontroller, consider starring the repo so others can find it.
