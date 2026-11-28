# ASSET CATALOG & LICENSE LEDGER (ASSET-FIRST POLICY)

> Tài liệu đồng bộ với `ASSET_MANIFEST.md` và `game_assets/manifests/ASSET_MANIFEST.json`. Quá trình kiểm định tự động được quản lý bởi `game_assets/scripts/asset_library_manager.py`.

## 1. Tài Nguyên Đang Chạy Thực Tế Trong Bản Dựng Android (`app-debug.apk`)
- **Filament Lab GLB 2.0 CC0 Bundle (`app/src/main/assets/models/`):**
  - `vanguard_modular_1k.glb` (TITAN-01 VANGUARD MK-IV — 6.384 triangles, 22 nodes phân tầng, 10 animation clips, 7 texture PBR nhúng).
  - 4 đạo cụ Poly Haven CC0 1.0: `ammo_box_1k.glb`, `Barrel_01_1k.glb`, `utility_box_01_1k.glb`, `portable_generator_1k.glb`; nhóm GLB này được catalog nạp trong Filament Lab, không phải bằng chứng gameplay dùng chúng. `Barrel_01` và `utility_box_01` nay có thêm runtime derivative riêng cho GLES gameplay. `ammo_box` là multi-node và rất nhỏ (0,18m); `portable_generator` có 26.419 tris/4 node, cần LOD/đánh giá trước khi cân nhắc gameplay.
- **Procedural Articulated 3D Meshes (`ProceduralMeshBuilder.kt`):** Human Mode, 4 Titan dự bị (`Phantom`, `Artillery`, `Berserker`, `Guardian`), 4 lớp quái vật ngoại lai và Boss `XENON` trên OpenGL ES 3.0.
- **Procedural PCM Audio Bank (`ProceduralAudioEngine.kt`):** Âm thanh tổng hợp thời gian thực offline qua `AudioTrack`.
- **Bundled Google Fonts (`res/font/`):** `Orbitron`, `Space Grotesk`, `JetBrains Mono` (`SIL OFL 1.1`).
- **Custom Studio UI Art (`res/drawable/`):** `img_titan_icon_1795625512468.jpg`, `img_hangar_hero_1795625513651.jpg`.
- **Mission battlefield dressing (`TitanGLRenderer.kt`, GLES 3.0):** Năm model Poly Haven CC0 dùng trong gameplay: `Barrel_01`, `Barrel_02`, `utility_box_01`, `utility_box_02`, `steel_frame_shelves_01`. Tám vị trí phi va chạm và khoảng cách culling giữ nguyên; 6 instance mesh/texture imported (2 thùng, 2 tủ, 2 kệ; mỗi loại có biến thể) và 2 crate procedural. Model static được chuyển offline sang `TMSH` (12 floats/vertex) + base-color JPEG 512px; không đổi renderer gameplay khỏi GLES. Procedural fallback còn nguyên. GLB gốc/CC0 vẫn trong `game_assets/`; `Barrel_01`/`utility_box_01` cũng tiếp tục được bundle cho Filament Lab, nhưng chỉ runtime derivative được gọi bởi gameplay renderer. Mã nguồn, cấu trúc file, converter/test đã kiểm tra; chưa build Android hoặc chạy device QA trên Redmi 15 5G.

## 2. Tài Nguyên CC0 1.0 Đã Tải Sẵn Trong Kho Universal (`game_assets/`)
- **GLB nguồn môi trường/đạo cụ chiến trường trong `game_assets/processed/environments/` (ba model đã có runtime GLES derivative):**
  - `Barrel_02_1k.glb` (Poly Haven CC0 1.0 — 2.688 tris; runtime `scenery/barrel_02.mesh` + JPEG; `INTEGRATED_GAMEPLAY_GLES_UNQA`)
  - `steel_frame_shelves_01_1k.glb` (Poly Haven CC0 1.0 — 4.348 tris; runtime scaled 0.12x; `INTEGRATED_GAMEPLAY_GLES_UNQA`)
  - `utility_box_02_1k.glb` (Poly Haven CC0 1.0 — 6.268 tris; runtime `scenery/utility_box_02.mesh` + JPEG; `INTEGRATED_GAMEPLAY_GLES_UNQA`)
  - `abandoned_tank_farm_01_1k.hdr` (Poly Haven CC0 1.0 — 1K HDRI, cần `cmgen` sang KTX trước khi nạp IBL trực tiếp vào Filament).
- **Đạo cụ Poly Haven trong `game_assets/processed/props/`:** `Barrel_01_1k.glb` (2.682 tris) và `utility_box_01_1k.glb` (4.404 tris) nay có runtime derivative và thay thế variant ở các slot scenery hiện hữu (`INTEGRATED_GAMEPLAY_GLES_UNQA`); `ammo_box` vẫn chỉ Lab do multi-node/kích thước nhỏ, `portable_generator` vẫn Lab do 26.419 tris/4 node.
- **Vật liệu PBR 1K JPG + Godot `.tres` (`game_assets/processed/materials/`):**
  - `Metal049A`, `Concrete034`, `DiamondPlate008C`, `Asphalt012` (ambientCG CC0 1.0).
- **Linh kiện Mech Poly Haven CC0 thô (`game_assets/raw/mech_parts/`):**
  - `modular_industrial_pipes_01`, `old_military_compressor`, `power_box_01`, `vintage_spacecraft_instrument`, `rusted_wheel_rim_01`.

## 3. Chính Sách Loại Trừ Nguồn Không Thuần CC0
- **Từ chối:** Quaternius các gói áp dụng **Quaternius Attribution License (QAL)**, **Adobe Mixamo** (không phải CC0 1.0), và mọi mô hình Sketchfab không gắn nhãn **CC0 1.0 Public Domain** xác thực.
- **Tài nguyên cần bổ sung giai đoạn tiếp theo (chỉ mở rộng sau khi QA Redmi 15 5G đạt chuẩn):** GLB riêng cho `Phantom` / `Artillery` / `Berserker` / `Guardian`, mô hình Human Pilot CC0 chuẩn, và gói âm thanh `.ogg` CC0 (Freesound CC0 / Kenney Audio).

## 4. Stage 3 — Bổ Sung 2026-11-28

- **`plastic_crate_02`** (Poly Haven CC0 1.0 — 5.840 tris, 1 node, 1 material): runtime `scenery/plastic_crate_02.mesh` (840.972 B) + JPEG 512×512 thay hai crate procedural tại scenery slot 0 và 3; scale runtime 3,4×; fallback `supplyCrateMesh` giữ nguyên; trạng thái `INTEGRATED_GAMEPLAY_GLES_UNQA`.
- **Font `Be Vietnam Pro`** (SIL OFL 1.1): `regular`/`medium`/`bold` trong `app/src/main/res/font/`; phủ 100% bộ ký tự tiếng Việt kiểm tra bằng fontTools; dùng cho `titleMedium`, `titleSmall`, `bodyLarge`, `bodyMedium` trong `Type.kt`. License text: `licenses/OFL-1.1-BeVietnamPro.txt`.
- **Ứng viên bị loại:** `wooden_military_crate` (22.986 tris), `wooden_crate_02` (2 node, packer tĩnh không hỗ trợ), `old_military_crate` (10.476 tris). File nguồn giữ tại `game_assets/raw/crates/_rejected/`, không nằm trong manifest.
- Chi tiết: `docs/ASSET_GAP_ANALYSIS.md` và `docs/ASSET_IMPORT_REPORT.md`.

## 5. Stage 4 — Âm Thanh CC0 (2026-11-28)

- **`oga_sci_fi_sfx_pack`** (OpenGameArt, tác giả rubberduck, CC0 1.0): 9 cue OGG Vorbis trong `app/src/main/assets/sfx/` — `shoot_01`, `retro_laser_01`, `retro_explosion`, `terminal_01`, `beep_03`, `retro_beep_01`, `weird_05`, `retro_beep_02`, `explosion_01`; tổng 252 KB. Archive gốc: `game_assets/raw/audio/sci-fi-sfx.zip`.
- Tích hợp qua `ProceduralAudioEngine` (SoundPool) cho vũ khí, va chạm, UI, cảnh báo; `STEP_HEAVY`, `RADIO_STATIC`, `SERVO_HISS` vẫn dùng tổng hợp PCM làm fallback.
- Kiểm thử: `game_assets/scripts/test_audio_assets.py`. Trạng thái `INTEGRATED_GAMEPLAY_AUDIO_UNQA` — chưa nghe trên thiết bị.

## 6. Harvester V1 + `barrel_03` (2026-11-28)

- **Harvester:** `game_assets/scripts/harvest.py` + package `harvester/` — adapter Poly Haven/ambientCG/OpenGameArt, license gate GREEN/YELLOW/RED, download có giới hạn dung lượng, resume, SHA-256, kiểm tra archive, chống trùng lặp. Provider bị chặn: Sonniss (EULA cấm AI/ML), Sketchfab/Poly Pizza (cần token/API key), Kenney (không truy cập được), Quaternius (không có API).
- **`barrel_03`** (Poly Haven CC0 1.0, Serhii Khromov, 1.473 tris, 1 node): lấy qua harvester → pack GLB → chuyển `TMSH`; dùng làm biến thể barrel ở slot 4 cho zone `INDUSTRIAL_YARD` và `MILITARY_BUNKER`, các zone khác vẫn dùng `barrel_01`. Không tăng draw call; fallback procedural giữ nguyên. Trạng thái `INTEGRATED_GAMEPLAY_GLES_UNQA`.
- Test: `test_harvester.py` (16 test offline) + toàn bộ suite asset (28 test) đạt.

## 7. Production Asset Hygiene (V2.1)

- `vanguard_modular_1k.glb` (5,66 MB) và `portable_generator_1k.glb` (4,19 MB) chỉ còn trong `app/src/debug/assets/models/`; debug APK có đủ, release APK/AAB không đóng gói.
- Filament Lab trong release chỉ hiển thị các model main (ammo_box, Barrel_01, utility_box_01); trong debug hiển thị đủ 5 nhờ `BuildConfig.DEBUG`.
- Asset gameplay (scenery `.mesh`, sfx, font) giữ nguyên trong `main`.
- Không xóa file khỏi Git, không xóa tính năng Lab.
- Kiểm chứng: job CI `release-packaging-check` build release APK bằng keystore tạm và xác nhận 2 GLB vắng mặt; job debug xác nhận 2 GLB có mặt.
