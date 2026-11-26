# VANGUARD MK-IV — BÁO CÁO QA & ỔN ĐỊNH HÓA TRƯỚC KHI LÊN MÁY THẬT (REAL-DEVICE QA REPORT)

**Dự án:** `TITAN: LAST PILOT` (`com.aistudio.titanlastpilot.kxmpzq`)  
**Đối tượng kiểm định:** `TITAN-01 // VANGUARD MK-IV` (`vanguard_modular_1k.glb` + `FilamentPrototypeView` + `FilamentLabScreen` + 9-Part Damage + Gameplay Integration)  
**Trạng thái hiện tại:** **`VANGUARD READY FOR DEVICE QA`** *(Chưa đạt `VANGUARD DEVICE VERIFIED` vì chưa chạy trên Redmi 15 5G thực tế)*

---

## 1. Tóm Tắt Kiểm Toán & Sửa Lỗi Đợt QA Này

1. **Sửa căn chỉnh mặt đất & tọa độ GLB (`vanguard_specs.py`, `generate_vanguard_glb.py`, `GameRenderer.kt`):**
   - Khắc phục lỗi bàn chân chìm `-0.070 m` dưới mặt đất (`world_Y min = -0.070 m` -> **`0.000 m`**), kích thước thế giới thực `4.31 x 5.95 x 3.73 m`, tổng `6,384` triangles, `8,236` vertices, `22` nodes (`1` root + `14` mesh + `7` sockets), `14` materials, `7` ảnh PBR JPEG CC0 1.0 (`5,530 KB`, SHA-256 `cf5f2e608b399861...`).
2. **Sửa toán học Animation & Chống lệch pose giữa 10 clip (`generate_vanguard_glb.py`, `FilamentPrototypeView.kt`):**
   - Sửa dấu xoay glTF right-handed (`+Y` up, `-Z` forward) cho khớp gối (`Walk`, `Run`, `Destroyed` gập ra sau `-rx` thay vì gập ngược ra trước) và độ nghiêng thân (`Run`/`Walk`/`Destroyed`/`Stagger`).
   - Bổ sung đủ **10 channel / 10 sampler cho toàn bộ 10/10 animation clip** (`Idle`, `Walk`, `Run`, `Turn`, `Aim`, `Shoot`, `Melee`, `HeavyAttack`, `Stagger`, `Destroyed`), đảm bảo chuyển từ `Destroyed` về `Idle`/`Aim` không bao giờ kẹt tư thế cũ.
   - `FilamentPrototypeView.selectAnimation()` áp dụng ngay `applyAnimation(..., 0f)` + `updateBoneMatrices()` để cập nhật khung hình tức thì kể cả khi Pause.
3. **Ổn định hóa vòng đời Filament & Chống Crash Native (`FilamentPrototypeView.kt`, `FilamentLabScreen.kt`, `MainActivity.kt`):**
   - Đồng bộ hóa `lifecycleLock` cho `UiHelper.RendererCallback`, `Choreographer.FrameCallback`, `loadGlbAsset`, `applyNinePartDamage`, `selectAnimation` và `destroyEngine()` (gọi `uiHelper.detach()` + `engine.flushAndWait()` trước khi giải phóng tài nguyên GPU, chặn callback trễ khi `isDestroyed == true`).
   - Thêm `onDetachedFromWindow()` và dùng `rememberSaveable` trong `FilamentLabScreen` + mở khóa xoay cảm biến (`SCREEN_ORIENTATION_SENSOR`) riêng cho `ROUTE_FILAMENT_LAB` trong `MainActivity.kt` để phục vụ stress-test xoay màn hình trên thiết bị thật.
   - Bổ sung bộ đo telemetry thật: `glbLoadTimeMs`, `fps`, `avgFrameTimeMs`, `maxFrameTimeMs`, `javaHeapUsedMb`, `nativeHeapAllocatedMb` (hiển thị giá trị đo trực tiếp trên Android, không bịa số).
4. **Hoàn thiện Hệ thống Hư hại 9 Bộ Phận & Cô lập Sandbox (`FilamentPrototypeView.kt`, `MechCatalog.kt`):**
   - Cấu hình tường minh `view.setVisibleLayers(0xFF, 0x01)` và toggle `0x00 / 0x01` cho `BACK_EQUIPMENT` và `WEAPONS` khi `DESTROYED`; tắt emissive của `ENERGY_CORE` & `HEAD` visor khi `DESTROYED`; khôi phục chuẩn màu riêng cho `VANGUARD_SHOULDER_POD` vs `VANGUARD_WEAPONS` khi sửa toàn bộ.
   - Sửa `MechCatalog.computeOperationalModifiers()` để phá hủy `BACK_EQUIPMENT` thực sự khóa `canDash = false` (khớp với `VANGUARD_DESIGN_SPEC.md` và `GameSimulation`).
   - Xác minh `FilamentLabScreen` hoàn toàn cô lập (Sandbox), không ghi/sửa Room Database hay trạng thái chiến dịch.

---

## 2. Phân Tách Bằng Chứng Kiểm Chứng (5 Nhóm Bắt Buộc)

### A. Đã xác minh bằng mã nguồn (Source Code Verified)
- `FilamentPrototypeView.kt`: Đồng bộ `lifecycleLock`, `view.setVisibleLayers(0xFF, 0x01)`, `rm.setLayerMask(..., 0x00 / 0x01)`, `engine.flushAndWait()`, `onDetachedFromWindow()`, bộ đo `glbLoadTimeMs` / `avgFrameTimeMs` / `maxFrameTimeMs` / `javaHeap` / `nativeHeap`.
- `FilamentLabScreen.kt`: `rememberSaveable` cho model/animation/damage 9 bộ phận, đồng bộ `AndroidView.update`, không gọi `TitanRepository` / Room DAO.
- `MainActivity.kt`: `ROUTE_FILAMENT_LAB` tách riêng khỏi `ROUTE_GAMEPLAY` (`TitanGLSurfaceView`) và hỗ trợ `SCREEN_ORIENTATION_SENSOR`.
- `MechCatalog.kt`: `canDash` kiểm tra cả `legsDestroyed == 0 && backEquipment?.isDestroyed != true`.
- `generate_vanguard_glb.py` & `vanguard_specs.py`: Tọa độ `TORSO Y=2.92`, `LEG Y=2.72`, `complete_channels()` đủ 10 track cho cả 10 clip.

### B. Đã xác minh bằng kiểm thử tự động (Automated Tests Verified)
- **`VanguardQaAuditTest` (4/4 PASSED):**
  1. Kiểm tra nhị phân glTF 2.0 `vanguard_modular_1k.glb`: `22` nodes, `14` materials, `7` ảnh PBR, `7` sockets, kiểm tra chân đứng chạm đất `globalMinY = 0.0f ± 0.002f`, chiều cao `~5.95 m`.
  2. Kiểm tra cả `10` animation clip: mỗi clip đủ `10` channels & `10` samplers, timestamps tăng ngặt, mọi clip đều có chuyển động thực tế.
  3. Kiểm tra map `9` `MechPartType` + `detachableAtZero` (`BACK_EQUIPMENT`, `WEAPONS`) + `extinguishEmissiveAtZero` (`HEAD`, `BACK_EQUIPMENT`, `ENERGY_CORE`) + khóa `canDash` trong `MechCatalog` & `GameSimulation` + phục hồi 100% khi sửa chữa.
  4. Kiểm tra đồng bộ `BundledCc0ModelCatalog`.
- **`TitanCoreSystemsTest` (9/9 PASSED):** Room v2 migration, phục hồi save hỏng, tương thích mô-đun, Human Mode + Cockpit transition, Boss Phase 2, đổi Mech dự bị, raycast camera, glTF validation 5 model.
- **`ExampleUnitTest` (1/1 PASSED).**
- **Tổng JVM Unit Tests:** **`14/14` PASSED (`0` failures, `0` skipped trong bộ JVM).**

### C. Đã xác minh bằng build (Build Verified)
- `:app:assembleDebug`: **BUILD SUCCESSFUL** -> `app/build/outputs/apk/debug/app-debug.apk` (**67 MB**).
- `:app:minifyReleaseWithR8` + `:app:compileReleaseKotlin`: **BUILD SUCCESSFUL** (0 lỗi ProGuard/R8 với Filament 1.75.1, Room, Compose, OpenGL ES 3.0).

### D. Đã xác minh trên thiết bị Android thật (Verified on Real Android)
- **Chưa có (0%).** Chưa cài đặt và chạy trên Redmi 15 5G trong container hiện tại.

### E. Chưa thể xác minh trong môi trường hiện tại (Not Yet Verifiable)
- Container không có Emulator và không có `adb` kết nối Redmi 15 5G, do đó chưa thể xác minh:
  - Hình ảnh PBR, ánh sáng rim, normal map và độ sạch lưới VANGUARD hiển thị thực tế trên màn hình Adreno GPU.
  - Độ mượt chuyển động 10 animation và hiệu ứng ẩn/đổi màu 9 bộ phận bằng mắt.
  - FPS thực tế, thời gian tải GLB (ms), spike biên dịch ubershader khung hình đầu, Java/Native Heap (MB) và mức nhiệt trên Redmi 15 5G.
  - Test xoay màn hình liên tục, Back lặp lại 5 lần và chuyển qua lại Filament Lab <-> OpenGL ES 3.0 gameplay trên máy thật.
  - `ExampleRobolectricTest` (blocked offline do môi trường không tải được `android-all` SDK 36).

---

## 3. Tài Liệu QA Liên Quan
- [VANGUARD_KNOWN_ISSUES.md](./VANGUARD_KNOWN_ISSUES.md)
- [VANGUARD_PERFORMANCE_REPORT.md](./VANGUARD_PERFORMANCE_REPORT.md)
- [VANGUARD_DEVICE_TEST_CHECKLIST.md](./VANGUARD_DEVICE_TEST_CHECKLIST.md)
