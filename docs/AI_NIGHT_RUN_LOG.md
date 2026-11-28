# AI NIGHT RUN LOG — 2026-11-28

## Cycle 0 — P0 verification
- `git status` sạch; HEAD `ebe10e2`.
- CI `46165615766`: cả 2 job success (debug + release packaging).
- `adb devices`: không có thiết bị → **DEVICE_QA_BLOCKED**.
- RAM: 3.776 MB tổng, ~1.217 MB available → chỉ chạy tác vụ Python nhẹ; không build Android local.

## Cycle 1 — Asset Processing V3 (code)
- Thêm `asset_processor/inspect.py`, `optimize.py`, CLI `process_assets.py`.
- Test mới `test_asset_processor.py` (8 test): 57/57 toàn suite.

## Cycle 2 — Chạy trên asset thật
- `report game_assets/processed`: 10 GLB, 1 asset vượt budget (`portable_generator_1k`, 26.419 tris).
- Tối ưu staging `barrel_03`: 573.188 B → 185.240 B (−67,7%), 3 texture 1024→512, geometry hash không đổi.

## Cycle 3 — Asset Intelligence cải thiện
- Thumbnail ambientCG qua endpoint preview chính thức (`metaimage-list`): catalog 15→19/21 thumbnail, thêm contact sheet `pbr_materials`.
- Thêm test ngân sách APK (main ≤10 MB, file đơn ≤6 MB, debug-only ≤12 MB): 58/58 test.

## Cycle 4 — Tài liệu + commit + CI
- `docs/ASSET_PROCESSING_V3.md`, `docs/AI_GAME_PROGRESS.md`, `docs/AI_GAME_ROADMAP.md`, log này.
- Commit và push; theo dõi CI (kết quả ghi trong `AI_NIGHT_RUN_REPORT.md`).

## Chưa làm (blocked / cần chủ sở hữu)
- Device QA: không có Redmi 15 5G kết nối ADB.
- KTX2/ETC2, mesh decimation, LOD: thiếu tool nhẹ / RAM.
- Skeletal loader: cần thiết kế + gate FPS trên thiết bị.

## Cycle 5 — Runtime integrity tests
- Thêm `test_runtime_assets.py`: `TMSH` header/vertex count khớp tam giác GLB nguồn, texture runtime 512² JPEG, renderer tham chiếu đủ 7 mesh.
- Suite: **61 test**.

## Cycle 6 — Harvester × V3 integration
- `harvest.py fetch` chạy inspector V3 trên GLB/glTF vừa tải, gộp node/triangle/material/UV/rig thật vào classification và lưu `inspection` trong record.
- Thêm `harvest.py inspect <id>`; kiểm tra thật trên `polyhaven:barrel_03`: 1.473 tris, 1 node, 3 ảnh, UV có, 0 issue.
- Suite: 62 test.

## Cycle 7 — CI cuối
- Run `46166814368`: success cả build debug và release packaging check.
- Debug artifact 48.405.916 B; release APK 38.475.397 B (đo trong log CI).
- Báo cáo phiên: `docs/AI_NIGHT_RUN_REPORT.md`.

---

# RUN 2 — 2026-11-28 (tiếp)

## Cycle 1 — P0
- HEAD `fa9ebe2`, CI `46166999828` success; `adb devices` rỗng → DEVICE_QA_BLOCKED.
- RAM trống ~2,2 GB.

## Cycle 2 — V3.1 spec validation
- Thêm kiểm tra: bufferView/accessor vượt biên, index vượt vertex count, POSITION NaN/Inf, node cycle, node/mesh thiếu, image không dùng, primitive không phải TRIANGLES.
- 5 test mới; suite **67 test**.
- Quét lại 10 GLB: chỉ `portable_generator_1k` vượt budget; không false positive.
