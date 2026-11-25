# TEST REPORT — TITAN: LAST PILOT (CC0 ASSET FACTORY & FILAMENT PROTOTYPE)

## 1. Kết Quả Kiểm Thử Tự Động (JVM Offline / JUnit 4)
Lệnh xác minh:
`gradle :app:testDebugUnitTest --tests "com.example.TitanCoreSystemsTest" --tests "com.example.ExampleUnitTest"`

| Bộ Test | Số Ca Kiểm Thử | Kết Quả | Phạm Vi Đã Xác Minh |
| :--- | :---: | :---: | :--- |
| `TitanCoreSystemsTest` | 9 | **PASSED (9/9)** | Seed 5 Mech & khóa triển khai Mech hỏng; tương thích mô-đun & bộ chuyển đổi Alien; Human Mode stealth/crouch/jump/input cancel + Mission 1 hoàn thành; Titan bắn/cận chiến/kỹ năng + đổi Mech dự bị (cooldown 25s) + Boss Phase 2; hư hại 9 bộ phận & lưu Room; chống trùng thưởng `runId` + thưởng replay 30% + phục hồi save hỏng (`NaN`/âm); `MIGRATION_1_2` & CameraMode; camera ray collision + resolutionScale + enemy hit flash; **kiểm tra container nhị phân glTF 2.0 `.glb` cho cả 4 model CC0 đóng gói trong APK + hợp đồng `GameRenderer`** |
| `ExampleUnitTest` | 1 | **PASSED (1/1)** | Kiểm tra cơ sở JVM |
| `ExampleRobolectricTest` | 1 | **BLOCKED (Offline)** | Không tải được `android-all` SDK 36 qua mạng trong container |

## 2. Xác Minh GLB Asset Pipeline (`game_assets/scripts/build_and_validate_assets.py`)
- Xem chi tiết tại `game_assets/manifests/VALIDATION_REPORT.md` và `game_assets/manifests/ASSET_MANIFEST.json`.
- 4 model GLB 2.0 (`ammo_box_1k.glb`, `Barrel_01_1k.glb`, `utility_box_01_1k.glb`, `portable_generator_1k.glb`) đều đạt chuẩn (`Normals=True`, `UV0=True`, `embedded JPEG textures`, `bounds > 0`).

## 3. Xác Minh R8 & Biên Dịch Release
- `:app:minifyReleaseWithR8` + `:app:compileReleaseKotlin`: **BUILD SUCCESSFUL (0 lỗi)**.
- `app/build/outputs/apk/debug/app-debug.apk`: **BUILD SUCCESSFUL (56 MB, bao gồm thư viện native Filament 1.75.1 và 4 model GLB)**.

## 4. Hạng Mục Chờ Kiểm Thử Trên Thiết Bị Thật (Redmi 15 5G / Android 7.0+)
- Đo FPS thực tế của `TitanGLRenderer` trong chiến đấu và `FilamentPrototypeView` trong `Settings -> Mở Filament PBR / GLB Lab`.
- Chụp ảnh thực địa màn hình trên thiết bị Android thật (ADB/Emulator không sẵn có trong sandbox).
