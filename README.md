# open-nfc

![open-nfc](site/og-cover.png)

[![Android CI](https://github.com/hoanglt1223/open-nfc/actions/workflows/android.yml/badge.svg)](https://github.com/hoanglt1223/open-nfc/actions/workflows/android.yml)
[![Release](https://img.shields.io/github/v/release/hoanglt1223/open-nfc)](https://github.com/hoanglt1223/open-nfc/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Open-source Android tool to read, decode, back up, write and emulate 13.56 MHz
NFC cards, the kind used as resident, elevator and smart-lock cards. Built with
Kotlin and Jetpack Compose.

**Website:** [nfc.hoangha.shop](https://nfc.hoangha.shop) · **Download:** [latest release](https://github.com/hoanglt1223/open-nfc/releases/latest)

> **Use it on cards you own or are authorised to test.** Cloning access cards you
> do not control may be illegal where you live. This is a learning and
> backup/diagnostic tool, in the spirit of MIFARE Classic Tool and NFC Tools.

## Features

- **Scan & decode** ISO 14443-A/B, ISO-DEP (Type 4 / DESFire), ISO 15693, FeliCa.
- **MIFARE Classic**: dictionary key recovery (built-in well-known keys + importable
  `.dic/.keys` dictionaries), full sector/block dump, access-bit decoding, MAD
  (Application Directory) parsing, value-block decoding.
- **MIFARE Ultralight / NTAG**: page read.
- **Card library** (Room) with JSON / MCT (`.mct`) / raw binary export & import.
- **Write** to writable tags, and **clone** (UID + data) to magic cards (gen2
  reliable, gen1a best-effort).
- **HCE** Type-4 NDEF emulation.
- **Experimental root module** to attempt UID spoofing on rooted NXP devices.
- Material 3 UI, Vietnamese + English.

## What a phone can and cannot do

| Capability | Supported | Note |
|-----------|-----------|------|
| Read 13.56 MHz HF cards | ✅ | UID always; MIFARE data needs keys |
| Read 125 kHz LF cards (EM4100, HID) | ❌ | Phones have no LF radio |
| Decode MIFARE Classic with known keys | ✅ | Dictionary + importable key files |
| Export / backup dumps | ✅ | `.json`, `.mct`, `.bin` |
| Write / clone to a magic card | ✅ | gen2 reliable, gen1a best-effort |
| Emulate a Type-4 / NDEF tag (HCE) | ✅ | Narrow; not UID-based cards |
| Emulate a UID-based card to a reader | ❌ (app) | Android HCE cannot set the UID; only vendor system wallets with an eSE can |

The UID a phone presents during emulation is controlled by the NFC controller
firmware, not the app — Google's public HCE API has no way to set it. Cloning a
UID-based access card therefore means writing a **physical magic card**, which
this app supports.

## Build

Requires Android SDK 35 and JDK 17+.

```bash
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # JVM unit tests
```

Open in Android Studio to run on a device (needs NFC).

## Architecture

Layered Kotlin (`ui → data → nfc/io → core`), manual DI via `AppContainer`
(no Hilt), Compose + Material 3 only. See [docs/architecture.md](docs/architecture.md).

## License

MIT — see [LICENSE](LICENSE).
