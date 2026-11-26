# TEST REPORT — TITAN: LAST PILOT (VANGUARD REAL-DEVICE QA & STABILIZATION)

## 1. Kết Quả Kiểm Thử Tự Động (JVM Offline / JUnit 4)
Lệnh xác minh:
`gradle :app:testDebugUnitTest --tests "com.example.TitanCoreSystemsTest" --tests "com.example.VanguardQaAuditTest" --tests "com.example.ExampleUnitTest"`

| Bộ Test | Số Ca Kiểm Thử | Kết Quả | Phạm Vi Đã Xác Minh |
| :--- | :---: | :---: | :--- |
| `TitanCoreSystemsTest` | 9 | **PASSED (9/9)** | Seed 5 Mech & khóa triển khai Mech hỏng; tương thích mô-đun & bộ chuyển đổi Alien; Human Mode stealth/crouch/jump/input cancel + Mission 1 hoàn thành; Titan bắn/cận chiến/kỹ năng + đổi Mech dự bị (cooldown 25s) + Boss Phase 2; hư hại 9 bộ phận & lưu Room; chống trùng thưởng `runId` + thưởng replay 30% + phục hồi save hỏng (`NaN`/âm); `MIGRATION_1_2` & CameraMode; camera ray collision + resolutionScale + enemy hit flash; kiểm tra nhị phân glTF 2.0 cho cả 5 model GLB CC0 |
| `VanguardQaAuditTest` | 4 | **PASSED (4/4)** | Kiểm tra `vanguard_modular_1k.glb` chạm đất chính xác `Y=0.00m` (`4.31 x 5.95 x 3.73m`), đủ `22` nodes, `14` materials, `7` ảnh CC0, `7` sockets; kiểm tra tất cả `10` animation đủ `10` channels/clip (không kẹt pose khi đổi clip) & có chuyển động thực tế; xác minh map `9` `MechPartType` + `BACK_EQUIPMENT` khóa `canDash` trong `MechCatalog` & `GameSimulation` + phục hồi toàn phần; xác minh metadata sandbox |
| `ExampleUnitTest` | 1 | **PASSED (1/1)** | Kiểm tra cơ sở JVM |
| `ExampleRobolectricTest` | 1 | **BLOCKED (Offline)** | Không tải được `android-all` SDK 36 qua mạng trong container |

## 2. Xác Minh GLB Asset Pipeline
- `game_assets/manifests/VALIDATION_REPORT.md`, `VANGUARD_NODE_HIERARCHY.json`, `VANGUARD_ANIMATION_MANIFEST.json`, `VANGUARD_DAMAGE_MAPPING.json`.
- `vanguard_modular_1k.glb`: PASS (`6,384` triangles, `8,236` vertices, `22` nodes, `10` animations x `10` channels, `7` CC0 PBR JPEG textures, `5,530 KB`, grounded `Y = 0.000 m`, SHA-256 `cf5f2e608b399861...`).

## 3. Xác Minh R8 & Biên Dịch Release
- `:app:minifyReleaseWithR8` + `:app:compileReleaseKotlin`: **BUILD SUCCESSFUL (0 lỗi)**.
- `app/build/outputs/apk/debug/app-debug.apk`: **BUILD SUCCESSFUL (67 MB)**.

## 4. Báo Cáo QA Chi Tiết & Checklist Thiết Bị Thật (Redmi 15 5G)
- Xem bộ 4 tài liệu QA tại `docs/qa/`:
  - `docs/qa/VANGUARD_REAL_DEVICE_QA.md`
  - `docs/qa/VANGUARD_KNOWN_ISSUES.md`
  - `docs/qa/VANGUARD_PERFORMANCE_REPORT.md`
  - `docs/qa/VANGUARD_DEVICE_TEST_CHECKLIST.md`
