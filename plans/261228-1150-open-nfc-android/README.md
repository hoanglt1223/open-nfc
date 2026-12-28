# open-nfc — Android NFC card tool

Mã nguồn mở, Android native (Kotlin + Jetpack Compose). Đọc / giải mã / backup / ghi
các loại thẻ HF (13.56MHz) dùng trong thẻ cư dân, thang máy, khóa cửa thông minh.

## Phạm vi khả thi (đã chốt với giới hạn phần cứng)

| Tính năng | Android app làm được? | Ghi chú |
|-----------|----------------------|---------|
| Đọc UID + tech (A/B, ISO-DEP, ISO15693) | ✅ | Luôn được với thẻ 13.56MHz |
| Đọc data MIFARE Classic | ✅ (cần key) | Dictionary + key đã lộ; không brute-force Crypto-1 bằng điện thoại |
| Đọc Ultralight / NTAG / DESFire (UID+ATR) | ✅ | DESFire chỉ metadata trừ khi có key |
| Backup / export dump (.json, .mct, .bin) | ✅ | Giá trị chính so với ví hệ thống |
| Ghi ra thẻ writable (NTAG, Classic có key) | ✅ | |
| Ghi clone ra thẻ **magic** (gen1a/gen2, đổi UID) | ✅ | Đường "clone để dùng nơi khác" thực tế |
| HCE giả lập thẻ **Type-4 / NDEF** | ✅ (hẹp) | APDU-based; không áp dụng cho đa số thẻ UID-based |
| Giả lập **UID** thẻ cư dân/thang máy để quẹt cửa | ❌ | Chỉ ví OEM (iQOO/Xiaomi) làm được qua firmware riêng; Google khóa HCE UID |
| Thẻ **125kHz LF** (EM4100, T5577, HID) | ❌ | Điện thoại không có phần cứng LF |

## Stack
- Kotlin 2.x, Jetpack Compose, Material 3
- Room (lưu thư viện thẻ), DataStore (settings)
- minSdk 26, targetSdk 35
- Lõi Rust (JNI/uniffi): hoãn — chỉ tách khi cần share với desktop/Proxmark

## Kiến trúc module (package)
```
com.opennfc
  nfc/      đọc thẻ: NfcReader, CardTech, MifareClassicReader, KeyDictionary
  hce/      OpenNfcHostApduService (Type-4)
  magic/    ghi thẻ magic gen1a/gen2
  data/     Room: CardEntity, CardDao, AppDatabase; export/import
  model/    ScannedCard, CardType
  ui/       Compose: Scan, CardList, CardDetail, Hce, Settings
```

## Phases
1. ✅ **Scaffold + đọc cơ bản** — Gradle, manifest, foreground dispatch, đọc UID/tech, UI quét.
2. ✅ **MIFARE Classic** — dictionary key, đọc full dump, hiển thị sector + access bits, lưu Room.
3. ✅ **Backup/Export** — .json / .mct / .bin; import lại qua SAF.
4. ✅ **Ghi thẻ** — writable tag (TagWriter) + magic gen1a/gen2 (MagicCardWriter).
5. ✅ **HCE Type-4** — máy trạng thái NDEF đầy đủ + màn chọn nội dung, nêu rõ giới hạn.
6. ✅ **Hoàn thiện** — điều hướng bottom-bar, dark theme động, Settings.
7. ✅ **Module root spoof UID (best-effort)** — RootShell + UidSpoofModule, backup/restore
   config NXP, đánh dấu "thử nghiệm" trong UI. Chạy lệnh thật, báo đúng output, không giả success.

Kiến trúc chi tiết: `docs/architecture.md`. i18n vi/en: chưa (chuỗi hiện hard-code tiếng Việt).

## Câu hỏi mở
- Có cần bản desktop/Proxmark dùng chung lõi không? (quyết định việc tách Rust)
- Danh sách key dictionary khởi tạo: dùng bộ chuẩn (MCT well-known keys) — OK?
