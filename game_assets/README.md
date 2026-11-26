# UNIVERSAL MILITARY SCI-FI ASSET LIBRARY (V1)

Hệ thống kho tài nguyên dùng chung giữa **VANGUARD MK-IV** và **TITAN: LAST PILOT**, tuân thủ **Strict CC0 1.0** cho tài nguyên ngoài, đóng gói qua chuẩn **glTF 2.0 / GLB**, kiểm định tương thích theo 3 hồ sơ (`android-gles3`, `android-filament`, `godot4`) và khóa phát hành APK qua cổng **VANGUARD Device QA (Redmi 15 5G)**.

## Cấu Trúc Thư Mục V1

```text
├── asset_library/
│   ├── RENDERER_PROFILES.json   # Hồ sơ tương thích android-gles3, android-filament, godot4
│   ├── source/                  # Chỉ mục bất biến trỏ về tài nguyên gốc + bằng chứng nhập
│   ├── processed/               # Chỉ mục tài nguyên đã chuẩn hóa GLB 2.0 & PBR 1K
│   ├── validated/               # Chứng chỉ kiểm định GLB, 1K texture, animation & profile
│   ├── packages/                # Các gói export-package tách riêng theo target & project
│   └── quarantine/              # Cách ly asset lỗi cấu trúc, vượt 1K hoặc thiếu CC0 1.0
├── projects/
│   ├── VANGUARD_MK_IV/          # Release gate Redmi 15 5G & danh sách 5 GLB được phép trong APK
│   └── TITAN_LAST_PILOT/        # Cổng khóa APK release + vùng thử nghiệm candidates/
├── tools/
│   └── asset_library_manager.py # CLI chuẩn cho V1 (đồng bộ với game_assets/scripts/)
├── licenses/                    # CC0_1_0_EVIDENCE.json & LICENSE_MANIFEST.md
├── documentation/               # Implementation Plan, Lifecycle & Final Audit Report
├── downloads/                   # Nhật ký tải nguyên bản (không nhân đôi nhị phân)
└── game_assets/                 # Kho vật lý raw / processed / scripts (giữ nguyên tương thích ngược)
```

## Lệnh CLI (`tools/asset_library_manager.py`)

```bash
# 1. Tìm kiếm tài nguyên CC0 thật trên Poly Haven / ambientCG
python3 tools/asset_library_manager.py discover --source polyhaven --query barrel --limit 5

# 2. Quét & lọc kho tài nguyên theo danh mục / profile renderer
python3 tools/asset_library_manager.py scan
python3 tools/asset_library_manager.py filter --kind 3d --profile android-filament

# 3. Kiểm tra sâu GLB 2.0 (tam giác, PBR, độ phân giải texture 1K, skeleton & animation clips)
python3 tools/asset_library_manager.py inspect-glb app/src/main/assets/models/vanguard_modular_1k.glb

# 4. Kiểm định toàn bộ kho (SHA-256, 1K texture, NormalGL, CC0 evidence, release gate)
python3 tools/asset_library_manager.py audit

# 5. Đồng bộ thư mục V1 & xuất ASSET_MANIFEST.md / JSON / CC0 evidence
python3 tools/asset_library_manager.py export-manifest

# 6. Đóng gói theo profile & kiểm soát cổng phát hành
python3 tools/asset_library_manager.py export-package --project TITAN_LAST_PILOT --profile godot4 --mode candidate
python3 tools/asset_library_manager.py export-package --project VANGUARD_MK_IV --profile android-filament --mode release

# 7. Chạy bộ kiểm thử tự động V1 (7 test suites)
python3 game_assets/scripts/test_asset_library_v1.py
```
