# ANDROID PERFORMANCE & OPTIMIZATION — TITAN: LAST PILOT

## 1. Chiến Lược Tối Ưu Hóa Đã Áp Dụng Trong Mã Nguồn
- **Zero-Allocation Render Loop (`TitanGLRenderer.kt`):**
  - Không khởi tạo `FloatArray`, `Triple`, hay danh sách tạm trong `onDrawFrame()` và `drawArticulatedTitan()`; tái sử dụng mảng đệm `modelMatrix`, `mvpMatrix`, `normalMatrix`, `lightPosEye`, `tmpVec4`.
  - Chủ động giải phóng VBO cũ bằng `glDeleteBuffers` khi rebuild hình học Mech và reset cache VBO trong `onSurfaceCreated()` khi hệ điều hành tái tạo OpenGL context.
- **Distance Culling & Graphics Presets (`GameModels.kt` / `TitanGLRenderer.kt`):**
  - `LOW`: Khoảng cách dựng vật thể 62m, tối đa 24 hạt VFX, chi tiết mức 1.
  - `MEDIUM`: Khoảng cách dựng vật thể 82m, tối đa 60 hạt VFX, chi tiết mức 2.
  - `HIGH`: Khoảng cách dựng vật thể 115m, tối đa 120 hạt VFX, chi tiết mức 3.
- **Audio Pooling & Lifecycle (`ProceduralAudioEngine.kt`):**
  - Tổng hợp sẵn tệp `.wav` vào `cacheDir/sfx_bank/` trên luồng `Dispatchers.IO` và phát qua `SoundPool(maxStreams = 8)` hỗ trợ stereo pan trái/phải, suy hao theo khoảng cách và khóa chống spam (`minGapMs` 90ms–500ms).
  - Tạm dừng (`autoPause` / `onPause`) khi màn hình vào nền hoặc chuyển route để tránh hao pin/nhiệt.
- **Battlefield Audio & Contact Shadows:**
  - Bổ sung cue procedural đại bác xa, radio nhiễu và servo; ambience phát cách quãng 14–26 giây, có distance attenuation/pan và tiếp tục tuân theo volume, lifecycle, SoundPool cùng giới hạn stream hiện hữu.
  - Bóng dùng một radial-gradient mesh tái sử dụng, alpha blending và không dùng shadow map; bóng của địch chỉ bật từ MEDIUM, props chỉ bật ở HIGH để kiểm soát draw calls. Chưa benchmark trên thiết bị thật.
- **Scenery CC0 trên GLES (`TitanGLRenderer.kt`):** Năm mesh static (`Barrel_01/02`, `utility_box_01/02`, shelves) được chuyển offline bằng `game_assets/scripts/convert_static_glb_for_gles.py` sang packed vertex 12-float (`position/normal/color/emissive/UV`) và base-color JPEG 512px; GL upload/decode chỉ chạy trên GL thread khi tạo context, không có I/O/GC mới trong render loop. Tổng VBO payload là 2,936,160 bytes (~2.80 MiB); năm texture 512² cùng mipmaps dùng khoảng 6,990,505 bytes (~6.67 MiB, uncompressed RGBA estimate, đúng bộ đếm integer trong renderer). Giữ nguyên 8 vị trí và số draw calls scenery: 2 crate procedural + 2 barrel + 2 utility box + 2 shelves; mỗi slot của barrel/tủ dùng một variant model để không tăng instance count. Sáu imported instances có tổng tối đa 24,738 triangles khi cùng hiển thị; culling hiện có giới hạn phạm vi. Procedural fallback giữ nguyên cho lỗi load. Đây là số tính theo dữ liệu, chưa phải benchmark FPS/VRAM thực tế.
- **Hướng Màn Hình Động:** Hangar chạy Portrait giảm tải viewport 3D; chỉ mở viewport 3D toàn màn hình Landscape khi triển khai nhiệm vụ.

## 2. Giới Hạn Đo Đạc Trong Môi Trường Sandbox
- Môi trường build cloud hiện tại **không có ADB hoặc thiết bị/Emulator gắn trực tiếp**, nên chưa có số liệu FPS, nhiệt độ hay GPU frame time đo trực tiếp trên phần cứng Android thực tế. Cần chạy kiểm thử thực địa trên thiết bị thật qua bảng `showPerformanceOverlay` tích hợp sẵn trong HUD.
- Tích hợp scenery CC0 mới chưa được build hoặc chạy trên Redmi 15 5G; xác minh shader compile, hiển thị/culling, texture memory, FPS, nhiệt độ và GL errors vẫn thuộc cùng cổng device QA hiện hữu. GLES gameplay renderer và Filament Lab vẫn tách biệt.
