# AI NIGHT RUN REPORT — TITAN: LAST PILOT

**Phiên:** overnight 2026-11-28
**Commit bắt đầu:** `ebe10e2`
**Commit mã cuối:** `6193b0e` (báo cáo này commit ngay sau)

## 1. Tổng quan chu kỳ

6 chu kỳ thực thi, không có vòng lặp rỗng:

| # | Việc | Kết quả |
|---|---|---|
| 0 | P0 verify git/CI/ADB | HEAD sạch; CI cũ 2 job xanh; **không có thiết bị ADB** |
| 1 | Asset Processing V3 (code) | package + CLI + 8 test |
| 2 | Chạy V3 trên asset thật | 10 GLB; tối ưu barrel_03 −67,7% |
| 3 | Asset Intelligence: preview ambientCG | 15→19/21 thumbnail |
| 4 | Runtime integrity tests + tài liệu | 3 test; docs tiến độ/roadmap/log |
| 5 | Harvester × V3 | record có inspection thật; lệnh `inspect` |
| 6 | CI + báo cáo | run cuối 2 job success |

## 2. Tính năng đã triển khai

- **Asset Processing V3** (`game_assets/scripts/asset_processor/`, `process_assets.py`):
  - `inspect`: node/mesh/primitive/material/texture/image, UV, polygon, texture thật, reference lỗi, budget mobile.
  - `optimize`: resize texture nhúng GLB (rebuild bufferView, giữ byte geometry), copy+resize glTF; luôn ghi bản sao.
  - `report`: quét thư mục, xuất JSON.
- **Harvester enrichment**: fetch GLB/glTF tự chạy inspector, lưu `inspection`, phân loại theo dữ liệu thật; thêm `harvest.py inspect <id>`.
- **Catalog**: thumbnail ambientCG qua endpoint preview chính thức; contact sheet `pbr_materials`.
- **Test mới**: `test_asset_processor.py` (8), `test_runtime_assets.py` (3), budget test packaging, inspection merge test.

## 3. Lỗi đã sửa

- `optimize_glb` từng làm sai `byteLength` của bufferView sau khi padding — phát hiện bởi test, đã sửa và xác minh hash geometry.
- Catalog: provider "Poly Haven" từng không khớp do khoảng trắng; dedupe theo `provider:asset_id` tránh trùng barrel_03.
- (Trước phiên, trong V2.1) lint release do backup rules và lỗi script `stat` trong CI.

## 4. Asset

- Không tải asset mới hàng loạt. Harvester chỉ dùng lại nguồn đã có (`barrel_03`) để kiểm chứng pipeline.
- Catalog hiện 21 asset, 19 thumbnail, 0 thumbnail thiếu file.
- Điểm cao nhất: `polyhaven:barrel_03` 75/100.

## 5. Kiểm thử

- **62/62 test Python offline** đạt (harvester, scoring, catalog, packaging, processor, runtime).
- Kotlin unit tests: đã sửa đường dẫn asset debug nhưng **CI không chạy unit test** (workflow chỉ assemble).
- Không chạy build Android trên laptop (RAM ~1,2 GB trống).

## 6. GitHub Actions

- Run cuối `46166814368` — **success** cả 2 job:
  - Build debug APK.
  - Verify release packaging (chặn 2 GLB Lab-only).
- Artifact debug: `titan-last-pilot-debug-6193b0e…` — **48.405.916 B**.
- Release APK đo trong CI: **38.475.397 B** (không upload artifact; ký bằng keystore tạm).

## 7. Device QA

**BLOCKED** — `adb devices` không có thiết bị. Không có FPS, RAM, nhiệt độ, logcat, screenshot nào được đo. Không đánh dấu tính năng nào là device-verified.

## 8. Phân loại trạng thái

| Mục | Trạng thái |
|---|---|
| Code V3 + tests | Đã làm, đã kiểm thử offline |
| Build debug/release | Đã build trên CI, xanh |
| Packaging split | Đã kiểm chứng bằng nội dung APK |
| Hiệu năng thiết bị | Chưa xác minh |
| Filament Lab trên máy thật | Chưa xác minh |
| Asset mới tích hợp gameplay | Không có trong phiên này |

## 9. Vấn đề mở

1. Chưa có QA Redmi 15 5G (ưu tiên cao nhất trước khi mở rộng).
2. `portable_generator_1k` 26.419 tris vượt ngưỡng; chỉ ở debug, chưa có LOD.
3. Chưa có KTX2/ETC2, mesh decimation.
4. Skeletal animation loader (Stage 7) chưa bắt đầu; model rigged vẫn chỉ ở Lab.
5. Catalog còn 2 asset không có preview chính thức.

## 10. Ưu tiên phiên tiếp theo

1. Device QA trên Redmi 15 5G; ghi FPS/RAM/nhiệt; xác nhận crate, barrel_03, audio, particle.
2. V3.1: nén texture ETC2/KTX2 bằng tool nhẹ hoặc CI; LOD cho asset >15k.
3. Thiết kế + prototype CPU skinning loader có gate FPS trước khi mở rộng.
4. Gameplay polish (camera/combat feel) sau khi có số đo hiệu năng.
