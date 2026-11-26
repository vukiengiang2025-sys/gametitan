# TITAN: LAST PILOT

**TITAN: LAST PILOT** là trò chơi hành động phiêu lưu 3D khoa học viễn tưởng hậu tận thế dành cho Android, kết hợp hai chế độ chơi song hành trong cùng một thế giới thành phố đổ nát: **Human Mode** (sinh tồn, ẩn nấp, chui lối hẹp, thu thập tài nguyên) và **Titan Mode** (điều khiển cỗ máy chiến đấu khổng lồ với hệ thống hư hại 9 bộ phận và tùy biến mô-đun liên Mech).

## Điểm Nổi Bật Đã Triển Khai

1. **Dual Delivery Architecture:**
   - **Bản dựng Android 3D thực thi trực tiếp:** Kotlin + Jetpack Compose + OpenGL ES 3.0 + Room Database (Offline 100%).
   - **Bộ Kiến trúc & GDScript Godot 4:** Nằm tại `godot4_blueprint/` và các tài liệu thiết kế chi tiết ở thư mục gốc, đồng thời xem trực tiếp trong ứng dụng tại tab **NOVA/Docs**.
2. **Bố Cục Màn Hình Linh Hoạt (Adaptive Orientation):**
   - **Portrait (Dọc):** Hangar, Kho Titan, Sửa chữa & Ghép nối 3D, Chiến dịch, NOVA Codex, Cài đặt.
   - **Landscape (Ngang):** Chiến đấu và thám hiểm 3D thời gian thực với hai cần điều khiển cảm ứng.
3. **4+ Lớp Titan Độc Bản:** `TITAN VANGUARD`, `PHANTOM STRIDER`, `SIEGE ARTILLERY`, `IRON BERSERKER`, và `AEGIS GUARDIAN` mở khóa trong chiến dịch.
4. **Hư Hại 9 Bộ Phận (Single Authoritative Damage State):** Đầu, Thân, Tay Trái/Phải, Chân Trái/Phải, Trang bị lưng, Vũ khí, Lõi năng lượng — ảnh hưởng trực tiếp tới tốc độ, nhảy/lướt, khóa vũ khí, độ chính xác và mô hình 3D.
5. **Tùy Chọn Camera Trong Cài Đặt:** Chuyển đổi tức thời giữa **Third-Person**, **Cockpit HUD**, và **Top-Down Tactical**.

## Tài Liệu Dự Án

- `GAME_DESIGN_DOCUMENT.md` — Thiết kế gameplay, 5 chương cốt truyện, 5 lớp Mech, kẻ địch và Boss.
- `TECHNICAL_ARCHITECTURE.md` — Kiến trúc Android OpenGL ES 3.0 + Room & ánh xạ sang Godot 4.
- `ASSET_CATALOG.md` & `ASSET_LICENSES.md` — Danh mục tài nguyên CC0 hợp pháp (Kenney, Quaternius, Poly Haven, ambientCG, Freesound).
- `ART_DIRECTION.md` — Định hướng mỹ thuật Stylized 3D High-Detail.
- `ANDROID_PERFORMANCE.md` — Ngân sách khung hình, LOD, Frustum Culling, Graphics Presets.

## GitHub Actions — Tự Động Build APK

Workflow `.github/workflows/build-apk.yml` tự chạy khi push, mở/cập nhật pull request hoặc chạy thủ công từ tab **Actions**. Workflow cài Java 17, Android SDK 36.1 và Gradle 9.3.1, build `:app:assembleDebug`, kiểm tra APK rồi thử lưu artifact trong 1 ngày. Nếu quota lưu trữ Actions đầy, bước upload phát cảnh báo nhưng kết quả build vẫn phản ánh việc build APK; xem **Actions → Android Debug APK → Summary/logs**. Khi upload thành công, tải APK tại **Actions → lần chạy → Artifacts**. Đây là APK debug để cài thử, không phải bản release đã ký bằng keystore phát hành.
