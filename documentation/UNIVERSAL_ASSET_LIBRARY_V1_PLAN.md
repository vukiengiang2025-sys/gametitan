# UNIVERSAL MILITARY SCI-FI ASSET LIBRARY — V1 IMPLEMENTATION PLAN

## 1. Mục tiêu kiến trúc
Xây dựng **Universal Military Sci-Fi Asset Library – V1** làm kho tài nguyên dùng chung giữa **VANGUARD MK-IV** (trọng tâm QA thiết bị thật) và **TITAN: LAST PILOT** (chiến dịch & thế giới mở), đồng thời cho phép đóng gói xuất khẩu đa engine (`android-gles3`, `android-filament`, `godot4`).

## 2. Cấu trúc thư mục chuẩn V1
```text
asset_library/
├── source/          # Siêu dữ liệu & nguồn gốc gốc bất biến (không ghi đè raw)
├── processed/       # Chỉ mục tài nguyên đã chuẩn hóa GLB 2.0 / PBR 1K
├── validated/       # Chứng chỉ kiểm định kỹ thuật & tương thích từng renderer
├── packages/        # Gói xuất theo profile (android-gles3 / android-filament / godot4)
└── quarantine/      # Cách ly asset lỗi cấu trúc, vượt 1K/2K hoặc thiếu bằng chứng CC0 1.0

projects/
├── VANGUARD_MK_IV/
│   ├── approved/    # Danh sách asset được phép có mặt trong APK & trạng thái QA Redmi 15 5G
│   └── integration/ # Quy tắc bảo toàn mô hình, animation & 9-part node VANGUARD
└── TITAN_LAST_PILOT/
    ├── candidates/  # Tài nguyên dùng chung đang thử nghiệm cho TITAN (chưa vào APK)
    └── approved/    # Cổng kiểm duyệt APK (khóa release cho đến khi VANGUARD qua Redmi 15 5G QA)

tools/
└── asset_library_manager.py   # Điểm chạy chính của Asset Library & QC Engine V1
```
*(Ghi chú tương thích ngược: toàn bộ thư mục `game_assets/` và `app/src/main/assets/models/` hiện có được giữ nguyên hoàn toàn.)*

## 3. Ba nguyên tắc vận hành bắt buộc
1. **Không phá vỡ VANGUARD:** Không thay đổi `vanguard_modular_1k.glb`, `BundledCc0ModelCatalog`, hay `FilamentPrototypeView` chỉ để thử asset mới.
2. **Release Gate cho TITAN APK:** Chế độ `export-package --project TITAN_LAST_PILOT --mode release` bị khóa cứng (`exit code 2`) khi `VANGUARD_MK_IV` chưa đạt `device_qa_passed = true` trên **Redmi 15 5G**. Chỉ cho phép xuất ở chế độ `candidate` / `godot4` staging.
3. **Một nguồn gốc — Đa đầu ra engine:** Quản lý một nguồn `CC0 1.0` duy nhất, kiểm định theo 3 hồ sơ renderer riêng biệt (`android-gles3`, `android-filament`, `godot4`) rồi mới đóng gói.
