# ART DIRECTION & ANDROID PERFORMANCE REPORT

## ART_DIRECTION.md — Định Hướng Mỹ Thuật
- **Phong cách:** Stylized 3D High-Detail — giáp nhiều lớp, khớp nối rõ ràng, lõi năng lượng phát sáng (emissive), silhouette tách biệt giữa 5 lớp Titan và 5 lớp địch.
- **Bảng màu chiến thuật:**
  - Nền tối công nghiệp: `#0B0F14` (Obsidian) & `#141B24` (Steel Surface)
  - Nhân loại / Vanguard: `#FF7A1A` (Amber) & `#00E5FF` (NOVA Cyan)
  - Công nghệ Ngoại lai: `#B44CFF` (Xenon Plasma Purple)
  - Cảnh báo / Hư hại: `#FF3B4E` (Critical Red) & `#FFB800` (Warning Gold)

## ANDROID_PERFORMANCE.md — Tối Ưu Android First
- **3 Mức Đồ Họa (Graphics Presets):**
  - `LOW`: Tối đa 24 hạt VFX, bán kính loại bỏ vật thể (Distance Culling) 62m.
  - `MEDIUM`: Tối đa 60 hạt VFX, bán kính culling 82m (mặc định).
  - `HIGH`: Tối đa 120 hạt VFX, bán kính culling 115m.
- **Đo lường thời gian thực:** HUD hiển thị trực tiếp `FPS`, `Draw Calls`, `Particle Count` và `RAM (MB)` từ `Runtime.getRuntime()`.
- **Quản lý bộ nhớ:** Không dùng texture nặng không nén; tái sử dụng VBO cho từng bộ phận Mech trên GPU thread.
