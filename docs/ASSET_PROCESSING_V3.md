# ASSET PROCESSING V3

**Ngày:** 2026-11-28
**Mã nguồn:** `game_assets/scripts/asset_processor/`, CLI `game_assets/scripts/process_assets.py`
**Nguyên tắc:** chỉ đọc nguồn; mọi tối ưu ghi ra bản sao/staging, không sửa asset gốc.

## 1. Năng lực

| Khả năng | Hàm | Ghi chú |
|---|---|---|
| Đọc GLB/glTF | `read_glb`, `load_asset` | GLB 2.0, kiểm tra header/chunk |
| Cấu trúc | `inspect_asset` | node, mesh, primitive, material, texture, image, accessor |
| Polygon count | `inspect_asset` | indices/3 hoặc POSITION/3 |
| UV | `inspect_asset` | phát hiện thiếu `TEXCOORD_0` |
| Texture | `inspect_asset` | giải mã ảnh nhúng/ngoài, kích thước thực |
| Reference lỗi | `inspect_asset` | image/texture/material thiếu, ảnh không giải mã được, URI ra ngoài thư mục |
| Spec validation | `inspect_asset` | bufferView/accessor vượt biên, index vượt vertex count, POSITION NaN/Inf, node cycle, node/mesh thiếu |
| Cảnh báo tối ưu | `inspect_asset` | image không được texture nào tham chiếu, primitive không phải TRIANGLES |
| Budget | `inspect_asset` | >8k tris prop, >15k tris mobile, >1024px texture |
| Tối ưu GLB | `optimize_glb` | resize texture nhúng, rebuild bufferView, giữ nguyên geometry |
| Tối ưu glTF | `optimize_gltf_dir` | copy + resize texture ngoài, giữ .bin |

## 2. Cách tối ưu GLB an toàn

1. Parse JSON + BIN chunk, giữ nguyên thứ tự `bufferViews`.
2. Chỉ resize các view thuộc `images`; mọi view còn lại (POSITION/NORMAL/TEXCOORD/indices) sao chép byte-for-byte.
3. Căn 4 byte, cập nhật `byteOffset`/`byteLength` (giữ đúng độ dài dữ liệu gốc) và `buffers[0].byteLength`.
4. Ghi file mới; nếu số tam giác hoặc số ảnh thay đổi → xóa output và báo lỗi.
5. Test xác minh accessor data trước/sau giống hệt; với asset thật `barrel_03`, cả 4 buffer hình học có SHA-256 trùng.

## 3. Kết quả trên asset thật

Quét `game_assets/processed` (10 GLB, 1 có issue):

| Asset | Tris | Texture | Issue |
|---|---:|---:|---|
| Barrel_01 / Barrel_02 / barrel_03 | 2.682 / 2.688 / 1.473 | 1024 | — |
| utility_box_01 / utility_box_02 | 4.404 / 6.268 | 1024 | — |
| steel_frame_shelves_01 | 4.348 | 1024 | — |
| plastic_crate_02 | 5.840 | 1024 | — |
| vanguard_modular_1k | 6.384 | 1024 | — (22 node, rigged: không dùng được ở GLES) |
| portable_generator_1k | 26.419 | 1024 | vượt ngưỡng 15k |

Tối ưu thử `barrel_03_1k.glb` → `game_assets/staging/optimized/barrel_03_512.glb`:

- Dung lượng: 573.188 B → **185.240 B** (−67,7%).
- 3 texture 1024² → 512²; geometry 1.473 tris không đổi.
- Toàn bộ buffer hình học giữ nguyên hash.

## 4. Lệnh

```bash
python3 game_assets/scripts/process_assets.py report game_assets/processed --out game_assets/manifests/processing_report.json
python3 game_assets/scripts/process_assets.py inspect <file.glb>
python3 game_assets/scripts/process_assets.py optimize <src.glb> --out <staging/out.glb> --max-texture 512
```

## 5. Giới hạn

- Không decimation/LOD: chưa có công cụ mesh simplification nhẹ, không cài Blender.
- Không nén KTX2/ETC2/ASTC: cần `basisu`/`toktx`; chưa đưa vào máy 4GB RAM.
- Chưa tự động thay asset runtime; tối ưu GLB là bước chuẩn bị, runtime vẫn dùng `TMSH` + JPEG 512 như hiện tại.
- Không xử lý skin/animation ngoài việc nhận diện (Stage 7).

## 6. Test

`game_assets/scripts/test_asset_processor.py` — 13 test offline:
inspect (geometry/texture/budget/UV), GLB lỗi, texture thiếu, index vượt biên, POSITION NaN, image không dùng, node cycle, asset sạch, resize không đổi geometry, chặn ghi đè nguồn, không re-encode texture nhỏ, optimize glTF thư mục, chặn destination trùng thư mục nguồn.

Quét lại 10 GLB trong `game_assets/processed`: chỉ `portable_generator_1k` có issue (26.419 tris), không có false positive mới.
