# VANGUARD MK-IV — BÁO CÁO HIỆU NĂNG & NGÂN SÁCH TÀI NGUYÊN (PERFORMANCE REPORT)

**Nguyên tắc trung thực dữ liệu:** Tài liệu này phân tách rõ **thông số ngân sách tĩnh (Static Asset Budget)** đã đo trực tiếp từ file GLB/APK trên máy build và **thông số runtime GPU/RAM thực tế** (chỉ đo được khi chạy trên thiết bị Android thật — tuyệt đối không bịa số liệu FPS/RAM).

---

## 1. Ngân Sách Tài Nguyên Tĩnh Đã Đo Thực Tế (`vanguard_modular_1k.glb`)

| Chỉ số | Giá trị đo thực tế | Ngưỡng mục tiêu Mobile (Android) | Đánh giá |
| :--- | :---: | :---: | :--- |
| **Triangles (Số tam giác)** | `6,384` tris | `< 12,000` tris / Hero Mech | Rất nhẹ, phù hợp Snapdragon / Adreno tầm trung |
| **Vertices (Số đỉnh)** | `8,236` verts | `< 15,000` verts | Tối ưu cho vertex shader trên mobile |
| **Nodes (Số nút cây phân cấp)** | `22` nodes (`1` root + `14` mesh + `7` sockets) | `< 35` nodes | Nhẹ, cập nhật ma trận xương nhanh |
| **Materials (Số vật liệu độc lập)** | `14` materials (`UbershaderProvider`) | `<= 16` | Đủ tách 9 nhóm hư hại + emissive riêng biệt |
| **Embedded Textures (Ảnh PBR nhúng)** | `7` ảnh JPEG 1K (từ CC0 Poly Haven & ambientCG) | `<= 8` texture 1K | Giảm áp lực băng thông VRAM |
| **Animation Clips** | `10` clips (`10` channels x `10` samplers mỗi clip) | Chuẩn glTF 2.0 `LINEAR` | Đồng bộ mọi khớp, không tốn chi phí skinning nặng |
| **Kích thước file `vanguard_modular_1k.glb`** | `5,530 KB` (~`5.40 MB`) | `< 8 MB` | Hợp lý với 7 ảnh PBR 1K nhúng trực tiếp |
| **OpenGL Gameplay Fallback** | Giữ nguyên `TitanGLRenderer` + `resolutionScale` (`0.72` / `0.85` / `1.00`) | `>= 30-60 FPS` | Không bị ảnh hưởng bởi Lab Filament |

---

## 2. Cơ Chế Đo Lường Runtime Đã Tích Hợp Vào Mã Nguồn (`FilamentPrototypeView.kt`)

Để phục vụ việc nghiệm thu trên **Redmi 15 5G**, `FilamentPrototypeView` đã được gắn các bộ đo runtime thật (mặc định là `0` cho tới khi render thực tế trên thiết bị Android):

1. **`glbLoadTimeMs`:** Đo thời gian đọc asset + `AssetLoader.createAsset()` + `ResourceLoader.loadResources()` bằng `System.nanoTime()`.
2. **`fps`:** Đếm số frame hoàn tất `renderer.beginFrame()` -> `renderer.render(view)` -> `renderer.endFrame()` trong cửa sổ 500ms.
3. **`avgFrameTimeMs` & `maxFrameTimeMs`:** Đo thời gian CPU chuẩn bị & gửi lệnh render mỗi frame (trung bình và đỉnh trễ trong cửa sổ 500ms).
4. **`javaHeapUsedMb`:** Đo qua `Runtime.getRuntime().totalMemory() - freeMemory()`.
5. **`nativeHeapAllocatedMb`:** Đo bộ nhớ native C++ (nơi Filament phân bổ buffer mesh, texture, gltfio) qua `android.os.Debug.getNativeHeapAllocatedSize()`.
6. **Ghi Log chẩn đoán:** Mỗi lần tải GLB hoàn tất đều ghi vào `LocalDiagnosticLogger` (có thể đọc lại trong `Settings -> Đọc Log`).

---

## 3. Bảng Ghi Nhận Đo Đạc Thực Tế Trên Redmi 15 5G (Chưa Điền — Chờ Chạy Thực Tế)

> **Lưu ý:** Không được điền ước lượng. Chỉ điền cột "Giá trị đo trên Redmi 15 5G" sau khi cài APK và quan sát trực tiếp HUD trong `FilamentLabScreen`.

| Hạng mục đo | Giá trị đo trên Redmi 15 5G | Ngưỡng kỳ vọng | Trạng thái |
| :--- | :---: | :---: | :---: |
| Thời gian tải `vanguard_modular_1k.glb` (`Load ms`) | *Chưa đo (Chờ thiết bị)* | `< 600 ms` | **E. Chờ thiết bị** |
| FPS ổn định khi phát `Idle` / `Walk` (`FPS`) | *Chưa đo (Chờ thiết bị)* | `>= 50 FPS` | **E. Chờ thiết bị** |
| Thời gian frame trung bình / đỉnh (`Frame avg/max ms`) | *Chưa đo (Chờ thiết bị)* | `< 16.6 ms` (avg) | **E. Chờ thiết bị** |
| Java Heap đang dùng (`Heap J:...M`) | *Chưa đo (Chờ thiết bị)* | `< 180 MB` | **E. Chờ thiết bị** |
| Native Heap sau khi mở Lab (`Heap N:...M`) | *Chưa đo (Chờ thiết bị)* | `< 180 MB`, không rò rỉ sau 5 lần Back | **E. Chờ thiết bị** |
| Tình trạng nóng máy / sụt FPS sau 3 phút xoay & test damage | *Chưa đo (Chờ thiết bị)* | Không thermal throttling nghiêm trọng | **E. Chờ thiết bị** |

---

## 4. Phân Loại Bằng Chứng
- **A. Đã xác minh bằng mã nguồn:** Logic đo nano-second và heap trong `FilamentPrototypeView.kt` + hiển thị HUD trong `FilamentLabScreen.kt`.
- **B. Đã xác minh bằng kiểm thử tự động:** Ngân sách tĩnh `6,384` tris, `22` nodes, `14` materials, `7` ảnh, `10` animation được kiểm tra bởi `TitanCoreSystemsTest`, `VanguardQaAuditTest` và script Python.
- **C. Đã xác minh bằng build:** Đóng gói thành công vào `app-debug.apk`.
- **D. Đã xác minh trên thiết bị Android thật:** **Chưa thực hiện.**
- **E. Chưa thể xác minh trong môi trường hiện tại:** Toàn bộ số đo FPS, Frame time ms, Java/Native Heap và shader compile hitch thực tế trên Adreno GPU của Redmi 15 5G.
