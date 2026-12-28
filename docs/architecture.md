# open-nfc — Architecture

## Nguyên tắc
- **Phân lớp một chiều**: `ui → data → nfc/io → core`. Lớp dưới không biết lớp trên.
- **KISS/DRY**: DI thủ công (AppContainer), không Hilt. Tái sử dụng gom ở `core/`.
- **UI libs**: chỉ Jetpack Compose + Material 3 + material-icons-extended + navigation-compose.
  Không thêm lib UI bên thứ ba (giữ APK nhỏ, tránh lệ thuộc).

## Lớp

```
com.opennfc
├─ core/            Thuần Kotlin, không phụ thuộc Android UI
│   ├─ Hex.kt            toHex / hexToBytes / formatUid  (nguồn DUY NHẤT)
│   ├─ AppDispatchers.kt io/default dispatchers (inject được để test)
│   └─ MifareAccess.kt   giải mã access bits của sector trailer
├─ model/           Data classes dùng chung mọi lớp
│   ├─ ScannedCard.kt    snapshot 1 lần quẹt
│   └─ CardType.kt       phân loại từ Tag.techList
├─ nfc/             Lớp phần cứng (android.nfc.*)
│   ├─ NfcReader.kt          điều phối đọc theo loại thẻ
│   ├─ MifareClassicReader.kt dictionary auth + đọc dump + thu key
│   ├─ UltralightReader.kt    đọc page NTAG/Ultralight
│   ├─ KeyDictionary.kt       key MIFARE phổ biến (mở rộng runtime)
│   ├─ TagWriter.kt           ghi thẻ writable (Classic có key, NTAG)
│   ├─ MagicCardWriter.kt     ghi block0/UID ra thẻ magic gen1a/gen2
│   ├─ root/UidSpoofModule.kt best-effort spoof UID khi máy đã root (thử nghiệm)
│   └─ hce/
│       ├─ OpenNfcHostApduService.kt  máy trạng thái Type-4 NDEF đầy đủ
│       └─ HcePayloadStore.kt         giữ NDEF đang phát (DataStore)
├─ io/              Serialize dump, không chạm phần cứng
│   ├─ DumpCodec.kt    .bin raw
│   ├─ MctCodec.kt     .mct (MIFARE Classic Tool)
│   └─ JsonCodec.kt    .json (kotlinx.serialization, full model)
├─ data/            Lưu trữ
│   ├─ CardEntity.kt / CardDao.kt / AppDatabase.kt
│   ├─ CardRepository.kt      interface
│   └─ CardRepositoryImpl.kt  Room + io codecs
├─ di/AppContainer.kt   wiring thủ công, sống trong Application
└─ ui/
    ├─ theme/        Theme + Type
    ├─ nav/          OpenNfcNavHost + Routes
    ├─ components/   HexDump, SectionCard, CardSummaryRow, StatePane (tái dùng)
    ├─ scan/         ScanScreen + ScanViewModel
    ├─ cards/        CardListScreen + CardListViewModel
    ├─ detail/       CardDetailScreen + CardDetailViewModel
    ├─ write/        WriteScreen + WriteViewModel
    ├─ hce/          HceScreen + HceViewModel
    └─ settings/     SettingsScreen
```

## Luồng dữ liệu
- `MainActivity` nhận Tag → `NfcReader.read()` → `ScannedCard` → `ScanViewModel`.
- Lưu: ViewModel → `CardRepository.save()` → Room (`CardEntity`).
- Chi tiết/clone: Repository đọc `CardEntity` → `ScannedCard` → UI / `TagWriter` / `MagicCardWriter`.
- Export: `CardRepository.export(id, format)` → codec trong `io/`.

## ViewModel
- Mỗi màn 1 ViewModel, nhận dependency qua `AppContainer` bằng `viewModelFactory`.
- State bằng `StateFlow`; không giữ Android ref trong ViewModel.

## Giới hạn đã biết (nhắc lại)
- HCE không set được UID → chỉ emulate Type-4/NDEF. Clone UID-based = ghi thẻ magic.
- Root module chỉ best-effort trên chip NXP hợp lệ; không bảo đảm, đánh dấu "thử nghiệm".
- Không đọc được thẻ 125kHz LF (thiếu phần cứng).
