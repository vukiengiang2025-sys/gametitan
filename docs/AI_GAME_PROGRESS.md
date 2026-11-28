# AI GAME PROGRESS — TITAN: LAST PILOT

**Cập nhật:** 2026-11-28 (overnight run)
**HEAD khi bắt đầu:** `ebe10e2`

## Đã hoàn thành

| Mốc | Commit | Trạng thái |
|---|---|---|
| Asset Harvester V1 | `2e03108` | Xong, CI xanh |
| Asset Intelligence V2 | `cdc579d` | Xong, 44 test |
| Packaging V2.1 (debug/release split) | `91539b8`, `0672e1e`, `ebe10e2` | Xong, CI 2 job xanh; release 38.475.397 B, debug 48.405.918 B |
| Asset Processing V3 | `989607f` | Xong code + 8 test; đã chạy trên 10 GLB thật |
| Catalog: thumbnail ambientCG | `989607f` | 19/21 asset có thumbnail, 3 contact sheet |
| Harvester × V3 inspection | `6193b0e` | Record có số liệu cấu trúc thật |
| V3.1 spec validation (run 2) | commit mới | buffer/accessor/index/NaN/cycle + warnings |

## Trạng thái test

- Python asset suite: **67 test**, tất cả offline.
- Device QA: **BLOCKED** — `adb devices` không có thiết bị.
- CI packaging: run `46166814368` success sau V3 (debug + release).

## Vấn đề còn mở

1. Chưa có QA thiết bị Redmi 15 5G: FPS, RAM, nhiệt, crate/barrel_03, audio, particle.
2. `portable_generator_1k` 26.419 tris vượt ngân sách — hiện chỉ ở debug; chưa có LOD.
3. Chưa có KTX2/ETC2 và mesh decimation.
4. `vanguard_modular_1k` có rig/animation nhưng runtime GLES chưa hỗ trợ skeletal animation.
5. Catalog còn 2 asset không có preview chính thức (mech composite, audio/font).

## Bước tiếp theo

1. QA thiết bị khi có Redmi 15 5G.
2. V3.1: nén texture KTX2/ETC2 nếu CI/Linux có tool nhẹ; LOD cho asset >15k.
3. Stage 7: prototype CPU skinning loader có gate FPS.
