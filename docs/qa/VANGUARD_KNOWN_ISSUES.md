# VANGUARD MK-IV — BÁO CÁO LỖI ĐÃ PHÁT HIỆN, ĐÃ SỬA & TỒN ĐỌNG (KNOWN ISSUES)

**Trạng thái tổng thể:** `VANGUARD READY FOR DEVICE QA` *(Chưa phải Device Verified — chờ nghiệm thu Redmi 15 5G)*

---

## 1. Các Lỗi Thực Tế Đã Phát Hiện & Sửa Trong Đợt QA Này

### [FIXED-01] Nguy cơ Crash Native (`SIGSEGV`) khi Thoát / Tạm dừng / Xoay màn hình `FilamentLabScreen`
- **Nguyên nhân gốc (`FilamentPrototypeView.kt`):**
  - `UiHelper.RendererCallback` (`onNativeWindowChanged`, `onDetachedFromSurface`, `onResized`) và `Choreographer.FrameCallback` không đồng bộ hóa với `destroyEngine()`. Nếu Android hủy `SurfaceView` bất đồng bộ trong khi `destroyEngine()` đã gọi `engine.destroy()`, callback `onDetachedFromSurface()` gọi `engine.destroySwapChain()` / `engine.flushAndWait()` trên con trỏ native đã giải phóng.
  - Ngoài ra `destroyEngine()` trước đó hủy `swapChain` sau khi hủy `renderer`/`view`/`scene` mà chưa gọi `engine.flushAndWait()` trước khi giải phóng tài nguyên GPU.
- **Cách đã sửa:**
  - Bổ sung `lifecycleLock`, cờ `@Volatile isDestroyed` & `isActive`, khóa toàn bộ `UiHelper.RendererCallback`, `doFrame`, `loadGlbAsset`, `applyNinePartDamage`, `selectAnimation`, `resumeRendering` và `destroyEngine`.
  - Bổ sung `onDetachedFromWindow()` để dừng `Choreographer` ngay khi view rời cửa sổ Compose.
  - Chuẩn hóa trình tự `destroyEngine()`: đánh dấu `isDestroyed = true` -> dừng `Choreographer` -> `uiHelper.detach()` -> `engine.flushAndWait()` -> hủy asset/loaders/entities/lights/camera/renderer/view/scene/swapChain -> `engine.destroy()`.

### [FIXED-02] Lệch pose giữa các Animation (`Destroyed` -> `Idle`/`Aim`/`Shoot`) & Sai dấu khớp gối (`Walk`/`Run`/`Destroyed`)
- **Nguyên nhân gốc (`generate_vanguard_glb.py`):**
  - Trước đây `Idle`, `Aim`, `Shoot`, `Melee`, `Stagger` chỉ key 3–4 node; vì glTF/Filament `Animator` giữ nguyên transform cuối của những node không có channel trong clip mới, việc chuyển từ `Destroyed` sang `Idle` làm VANGUARD bị kẹt gập gối/cúi người.
  - Kiểm tra toán học hệ trục glTF right-handed (`+Y` lên, `-Z` trước): với cẳng chân hướng `-Y`, góc quay `+X` làm cẳng chân gập **ra trước (`-Z`)** thay vì **ra sau (`+Z`)**; với thân hướng `+Y`, `+rx` ngả **ra sau** thay vì cúi **ra trước**. Do đó `Walk`/`Run` trước đó gập gối ngược chiều và ngả thân ngược khi chạy.
- **Cách đã sửa:**
  - Sửa dấu khớp cho `Walk`, `Run`, `Turn`, `Aim`, `Shoot`, `HeavyAttack`, `Stagger`, `Destroyed` theo đúng quy tắc bàn tay phải glTF (`+Y` up, `-Z` forward).
  - Bổ sung `complete_channels()` trong `generate_vanguard_glb.py` để **tất cả 10/10 animation clip** đều xuất đủ **10 channel/10 sampler** (gồm các node đặt lại tư thế chuẩn).
  - Trong `FilamentPrototypeView.selectAnimation()`, gọi ngay `animator.applyAnimation(activeAnimIndex, 0f)` + `animator.updateBoneMatrices()` để cập nhật pose tức thì kể cả khi đang Pause.

### [FIXED-03] Bàn chân chìm dưới mặt đất `-0.070 m` (`vanguard_modular_1k.glb`)
- **Nguyên nhân gốc (`vanguard_specs.py`):** `LEFT_LEG` / `RIGHT_LEG` đặt ở `Y = 2.65`, kết hợp `SHIN (-1.32)` + `FOOT (-1.18)` và đáy tấm bàn chân `-0.22` cho `world_Y min = -0.070 m`.
- **Cách đã sửa:** Nâng khớp hông lên `Y = 2.72 m` và thân lên `Y = 2.92 m`. Kiểm tra hình học sau tái tạo GLB xác nhận `GLOBAL_BOUNDS min Y = 0.000 m`, kích thước chuẩn `4.31 x 5.95 x 3.73 m`.

### [FIXED-04] `BACK_EQUIPMENT` bị phá hủy nhưng chưa khóa `Dash` trong logic thực tế
- **Nguyên nhân gốc (`MechCatalog.kt`):** Dù `VANGUARD_DESIGN_SPEC.md` và `VanguardNinePartNodeMapping` quy định phá hủy `BACK_EQUIPMENT` phải vô hiệu hóa động cơ lướt (`canDash = false`), hàm `computeOperationalModifiers()` trước đó chỉ kiểm tra `legsDestroyed == 0`.
- **Cách đã sửa:** Cập nhật `MechCatalog.computeOperationalModifiers()` để `canDash = legsDestroyed == 0 && backEquipment?.isDestroyed != true` và phát cảnh báo `"ĐỘNG CƠ LƯNG HỎNG: Khóa Lướt (Dash)!"`.

### [FIXED-05] Thiếu đồng bộ `LayerMask` chuẩn & Mất trạng thái Lab khi xoay màn hình
- **Nguyên nhân gốc (`FilamentPrototypeView.kt`, `FilamentLabScreen.kt`):**
  - `view.setVisibleLayers(0xFF, 0x01)` chưa được đặt tường minh khi khởi tạo view, và `defaultBaseColorFor` chưa phân biệt `VANGUARD_SHOULDER_POD` vs `VANGUARD_WEAPONS` khi sửa chữa lại toàn bộ.
  - `FilamentLabScreen` dùng `remember` thường thay vì `rememberSaveable`, khiến việc xoay dọc/ngang làm reset model, animation và trạng thái 9 bộ phận đang thử nghiệm.
- **Cách đã sửa:** Dùng `setVisibleLayers(0xFF, 0x01)` + bitmask `0x00 / 0x01`, phục hồi đúng màu theo `nodeName`, và chuyển trạng thái UI sang `rememberSaveable`.

---

## 2. Giới Hạn Hiện Tại & Vấn Đề Chờ Kiểm Chứng Thiết Bị Thật

| Mã | Mức độ | Mô tả | Trạng thái |
| :--- | :---: | :--- | :--- |
| `OPEN-01` | Cao | Chưa chạy trên Redmi 15 5G (Adreno GPU) để đo FPS, RAM thực tế, độ mượt animation và chất lượng PBR/Normal map | **Chờ thiết bị thật** |
| `OPEN-02` | Trung bình | Robolectric test (`ExampleRobolectricTest`) không chạy được offline trong container vì cần tải `android-all` SDK 36 qua mạng | **Blocked trong sandbox** |
| `OPEN-03` | Trung bình | `FilamentPrototypeView` là module Lab PBR độc lập (`Settings -> Filament Lab`), chưa thay thế `TitanGLRenderer` trong màn hình `GameplayScreen` cho tới khi Adreno QA đạt chuẩn | **Chủ đích kiến trúc** |
| `OPEN-04` | Thấp | Release APK có R8 minify đã xác minh, nhưng chưa ký `.aab`/`.apk` Release do không có keystore riêng (`my-upload-key.jks`) trong container | **Chờ keystore người dùng** |
| `OPEN-05` | Thấp | `FilamentPrototypeView` dùng `UbershaderProvider` (shader đa năng của Filament gltfio) thay vì `.filamat` biên dịch trước — cần kiểm tra shader warmup / first-frame hitch trên Adreno | **Cần đo trên Redmi 15 5G** |
| `OPEN-06` | Trung bình | Năm prop Poly Haven CC0 (Barrel_01/02, utility_box_01/02, steel_frame_shelves_01) đã nối vào GLES gameplay qua TMSH/UV/base-color texture; hai model mới thay variant tại slot scenery đã có nên không tăng số draw calls. Chưa build hoặc chạy trên Android; cần kiểm tra shader compile, scale/vị trí, texture upload, lỗi GL và chi phí FPS/RAM | **Chờ cùng vòng QA Redmi 15 5G; procedural fallback còn giữ** |

---

## 3. Phân Loại Bằng Chứng (Audit Status)
- **A. Đã xác minh bằng mã nguồn:** Toàn bộ 5 lỗi FIXED-01..05 đã kiểm tra trực tiếp trong `FilamentPrototypeView.kt`, `FilamentLabScreen.kt`, `MechCatalog.kt`, `GameRenderer.kt`, `generate_vanguard_glb.py`, `vanguard_specs.py`.
- **B. Đã xác minh bằng kiểm thử tự động:** `TitanCoreSystemsTest` + `VanguardQaAuditTest` + `ExampleUnitTest` + script audit hình học/animation Python.
- **C. Đã xác minh bằng build:** `:app:assembleDebug` và `:app:minifyReleaseWithR8`.
- **D. Đã xác minh trên thiết bị Android thật:** **Chưa có (0%).**
- **E. Chưa thể xác minh trong môi trường hiện tại:** Hình ảnh hiển thị trên màn hình, FPS thực tế, dung lượng RAM/VRAM trên Adreno, nhiệt độ máy, thao tác chạm đa điểm/xoay 360° thực địa.
