# ASSET CATALOG & LICENSE LEDGER (ASSET-FIRST POLICY)

> Tài liệu đồng bộ với `ASSET_MANIFEST.md` và `game_assets/manifests/ASSET_MANIFEST.json`. Quá trình kiểm định tự động được quản lý bởi `game_assets/scripts/asset_library_manager.py`.

## 1. Tài Nguyên Đang Chạy Thực Tế Trong Bản Dựng Android (`app-debug.apk`)
- **Filament GLB 2.0 CC0 Bundle (`app/src/main/assets/models/`):**
  - `vanguard_modular_1k.glb` (TITAN-01 VANGUARD MK-IV — 6.384 triangles, 22 nodes phân tầng, 10 animation clips, 7 texture PBR nhúng).
  - 4 đạo cụ Poly Haven CC0 1.0: `ammo_box_1k.glb`, `Barrel_01_1k.glb`, `utility_box_01_1k.glb`, `portable_generator_1k.glb` *(lưu ý QC: `portable_generator_1k.glb` 26.419 tris cần decimate LOD ở giai đoạn tối ưu sau QA thiết bị thật)*.
- **Procedural Articulated 3D Meshes (`ProceduralMeshBuilder.kt`):** Human Mode, 4 Titan dự bị (`Phantom`, `Artillery`, `Berserker`, `Guardian`), 4 lớp quái vật ngoại lai và Boss `XENON` trên OpenGL ES 3.0.
- **Procedural PCM Audio Bank (`ProceduralAudioEngine.kt`):** Âm thanh tổng hợp thời gian thực offline qua `AudioTrack`.
- **Bundled Google Fonts (`res/font/`):** `Orbitron`, `Space Grotesk`, `JetBrains Mono` (`SIL OFL 1.1`).
- **Custom Studio UI Art (`res/drawable/`):** `img_titan_icon_1795625512468.jpg`, `img_hangar_hero_1795625513651.jpg`.
- **Mission battlefield dressing (`TitanGLRenderer.kt`, GLES 3.0):** Ba asset môi trường Poly Haven CC0 đã được tích hợp vào gameplay: Barrel_02, utility_box_02 và steel_frame_shelves_01. Tối đa 8 vật thể phi va chạm được cull theo khoảng cách; 6 instance dùng mesh/texture imported và 2 crate giữ procedural. Meshes được chuyển offline sang `TMSH` (12 floats/vertex) + base-color JPEG 512px để bổ sung UV/sampler vào GLES renderer hiện có; không chuyển gameplay sang Filament. Mesh procedural tương ứng vẫn là fallback nếu asset không nạp được. Asset GLB gốc và giấy phép CC0 được giữ trong `game_assets/`; bản runtime là derivative. Tích hợp đã kiểm tra cấu trúc/dung lượng đầu ra và mã nguồn; chưa build hay benchmark/device QA trên Redmi 15 5G.

## 2. Tài Nguyên CC0 1.0 Đã Tải Sẵn Trong Kho Universal (`game_assets/`)
- **Môi trường & Đạo cụ chiến trường (Staged GLB 2.0 trong `game_assets/processed/environments/`):**
  - `Barrel_02_1k.glb` (Poly Haven CC0 1.0 — 2.688 tris; runtime `scenery/barrel_02.mesh` + JPEG; `INTEGRATED_GAMEPLAY_GLES_UNQA`)
  - `steel_frame_shelves_01_1k.glb` (Poly Haven CC0 1.0 — 4.348 tris; runtime scaled 0.12x; `INTEGRATED_GAMEPLAY_GLES_UNQA`)
  - `utility_box_02_1k.glb` (Poly Haven CC0 1.0 — 6.268 tris; runtime `scenery/utility_box_02.mesh` + JPEG; `INTEGRATED_GAMEPLAY_GLES_UNQA`)
  - `abandoned_tank_farm_01_1k.hdr` (Poly Haven CC0 1.0 — 1K HDRI, cần `cmgen` sang KTX trước khi nạp IBL trực tiếp vào Filament).
- **Vật liệu PBR 1K JPG + Godot `.tres` (`game_assets/processed/materials/`):**
  - `Metal049A`, `Concrete034`, `DiamondPlate008C`, `Asphalt012` (ambientCG CC0 1.0).
- **Linh kiện Mech Poly Haven CC0 thô (`game_assets/raw/mech_parts/`):**
  - `modular_industrial_pipes_01`, `old_military_compressor`, `power_box_01`, `vintage_spacecraft_instrument`, `rusted_wheel_rim_01`.

## 3. Chính Sách Loại Trừ Nguồn Không Thuần CC0
- **Từ chối:** Quaternius các gói áp dụng **Quaternius Attribution License (QAL)**, **Adobe Mixamo** (không phải CC0 1.0), và mọi mô hình Sketchfab không gắn nhãn **CC0 1.0 Public Domain** xác thực.
- **Tài nguyên cần bổ sung giai đoạn tiếp theo (chỉ mở rộng sau khi QA Redmi 15 5G đạt chuẩn):** GLB riêng cho `Phantom` / `Artillery` / `Berserker` / `Guardian`, mô hình Human Pilot CC0 chuẩn, và gói âm thanh `.ogg` CC0 (Freesound CC0 / Kenney Audio).
