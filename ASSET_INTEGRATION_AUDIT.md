# Kiểm kê tích hợp asset — TITAN: LAST PILOT

**Ngày:** 2026-11-27
**Phạm vi:** 18 record trong `game_assets/manifests/ASSET_MANIFEST.json`, đường nạp Filament Lab, renderer gameplay GLES và runtime files trong APK assets.
**Kết luận:** Trước thay đổi này, gameplay GLES dùng 3 asset scenery; thêm 2 prop tĩnh phù hợp (`Barrel_01`, `utility_box_01`) làm variant tại vị trí đã có. Hiện 5 mesh asset có thể được gọi bởi gameplay renderer; 6 instance mesh giữ nguyên trong 8 slot scenery (2 barrel, 2 utility box, 2 shelves), không tăng draw-call count. Các asset khác được giữ Lab-only, staged, hoặc chỉ là thành phần của composite theo lý do bên dưới.

## Cách xác định “đã tích hợp gameplay”

Chỉ tính asset là gameplay-integrated khi `TitanGLRenderer` GLES tải runtime mesh/texture và nhánh vẽ trong gameplay gọi asset đó. Việc GLB nằm trong APK, được liệt kê trong `BundledCc0ModelCatalog`, hoặc mở xem được ở Filament Lab **không** được tính là gameplay use. Gameplay renderer vẫn OpenGL ES 3.0; Filament tiếp tục chỉ là Lab/prototype. Không chuyển đổi gameplay sang Filament.

| # | Asset / vị trí nguồn | Trạng thái gameplay hiện tại | Bằng chứng / lý do |
|---:|---|---|---|
| 1 | `ammo_box` — `game_assets/processed/props/ammo_box_1k.glb`; APK `models/ammo_box_1k.glb` | **Filament Lab-only; chưa dùng gameplay** | Bundle/catalog trong Lab. GLB có 5 node/5 mesh, khoảng 4.382 tris và kích thước chỉ khoảng 0,087 × 0,181 × 0,258 m; converter GLES hiện tại chỉ nhận static single-root mesh. Không flatten/tăng draw calls trong vòng QA này. |
| 2 | `Barrel_01` — `game_assets/processed/props/Barrel_01_1k.glb`; APK `models/Barrel_01_1k.glb` | **Gameplay GLES + Filament Lab; device QA pending** | Mới thêm runtime `scenery/barrel_01.mesh` + JPEG; 1 node, 2.682 tris, texture 512×512. Được chọn ở slot barrel variant có sẵn; giữ nguyên số instance/draw calls. GLB gốc vẫn còn trong Lab. |
| 3 | `utility_box_01` — `game_assets/processed/props/utility_box_01_1k.glb`; APK `models/utility_box_01_1k.glb` | **Gameplay GLES + Filament Lab; device QA pending** | Mới thêm runtime `scenery/utility_box_01.mesh` + JPEG; static single-node, 4.404 tris, texture 512×512. Thay utility-box variant ở slot sẵn có; không thêm instance/draw call. GLB gốc vẫn còn trong Lab. |
| 4 | `portable_generator` — `game_assets/processed/props/portable_generator_1k.glb`; APK `models/portable_generator_1k.glb` | **Filament Lab-only; chưa dùng gameplay** | 26.419 tris, 4 node; vượt ngưỡng prop mobile 15k trong catalog, có rủi ro chi phí/độ phức tạp mesh. Giữ Lab; cần LOD/đánh giá device trước khi cân nhắc gameplay. |
| 5 | `abandoned_tank_farm_01` — `game_assets/processed/environments/abandoned_tank_farm_01_1k.hdr` | **Staged; chưa dùng gameplay hoặc Lab runtime** | HDRI cần bake/convert qua `cmgen` sang KTX và thiết lập IBL; GLES gameplay hiện không có đường nạp environment lighting phù hợp. |
| 6 | `Metal049A` — `game_assets/processed/materials/Metal049A/` | **Thành phần nguồn của VANGUARD composite; không được gameplay renderer dùng trực tiếp** | PBR maps có mặt trong library và là nguồn composite VANGUARD; gameplay mech vẫn procedural. GLES shader hiện không triển khai đầy đủ bộ PBR maps này. |
| 7 | `Concrete034` — `game_assets/processed/materials/Concrete034/` | **Staged PBR; chưa dùng gameplay** | Bộ Color/Normal/Roughness và Godot `.tres`; không có material binding/ground UV pipeline tương ứng trong renderer gameplay hiện tại. |
| 8 | `modular_industrial_pipes_01` — `game_assets/raw/mech_parts/modular_industrial_pipes_01/` | **Embedded/source component trong VANGUARD composite; không direct gameplay** | Manifest ghi đây là nguồn đã gộp vào `vanguard_modular_1k.glb`; bản gameplay mech không load GLB composite mà dựng mesh procedural. |
| 9 | `old_military_compressor` — `game_assets/raw/mech_parts/old_military_compressor/` | **Staged raw CC0 component; chưa tích hợp** | Không nằm trong loader gameplay hay composite VANGUARD đã kê khai; cần fitting/transform/material integration vào mech. |
| 10 | `power_box_01` — `game_assets/raw/mech_parts/power_box_01/` | **Staged raw CC0 component; chưa tích hợp** | Không có runtime loader hoặc slot gameplay gắn với component này; chưa xử lý tích hợp vào rig/procedural mech. |
| 11 | `vintage_spacecraft_instrument` — `game_assets/raw/mech_parts/vintage_spacecraft_instrument/` | **Staged raw CC0 component; chưa tích hợp** | Không có đường nạp trực tiếp trong gameplay; cần fitting vào model/rig, không tự động đưa vào chỉ vì đã tải. |
| 12 | `rusted_wheel_rim_01` — `game_assets/raw/mech_parts/rusted_wheel_rim_01/` | **Staged raw CC0 component; chưa tích hợp** | Chưa ánh xạ vào mesh/rig gameplay; chưa có runtime importer cho các raw component này. |
| 13 | `DiamondPlate008C` — `game_assets/processed/materials/DiamondPlate008C/` | **Thành phần nguồn của VANGUARD composite; không được gameplay renderer dùng trực tiếp** | PBR maps là nguồn composite VANGUARD; bản composite ở Filament Lab, còn mech gameplay dùng mesh procedural/GLES shader hiện tại. |
| 14 | `vanguard_modular_1k` — `game_assets/processed/mechs/vanguard_modular_1k.glb`; APK `models/vanguard_modular_1k.glb` | **Filament Lab-only; chưa dùng gameplay** | Composite 6.384 tris/22 node/10 animation clips/7 embedded textures, mở bởi Filament Lab. Gameplay mech vẫn được dựng bởi `ProceduralMeshBuilder`; giữ nguyên kiến trúc và cổng Redmi 15 5G QA. |
| 15 | `Barrel_02` — `game_assets/processed/environments/Barrel_02_1k.glb` | **Gameplay GLES; device QA pending** | Đã có `scenery/barrel_02.mesh` + JPEG; 2.688 tris; gọi từ nhánh scenery của `TitanGLRenderer`; procedural fallback còn giữ. |
| 16 | `steel_frame_shelves_01` — `game_assets/processed/environments/steel_frame_shelves_01_1k.glb` | **Gameplay GLES; device QA pending** | Đã có `scenery/steel_frame_shelves_01.mesh` + JPEG; 4.348 tris; render ở scale 0,12 do bounds nguồn cao khoảng 21,4 m; procedural fallback còn giữ. |
| 17 | `utility_box_02` — `game_assets/processed/environments/utility_box_02_1k.glb` | **Gameplay GLES; device QA pending** | Đã có `scenery/utility_box_02.mesh` + JPEG; 6.268 tris; gọi từ nhánh scenery của `TitanGLRenderer`; procedural fallback còn giữ. |
| 18 | `Asphalt012` — `game_assets/processed/materials/Asphalt012/` | **Staged PBR; chưa dùng gameplay** | Material pack Color/Normal/Roughness/Opacity có trong library; ground gameplay hiện chưa bind bộ material PBR này. |

## Phần vừa tích hợp và kiểm tra

- Thêm runtime derivative cho `Barrel_01` và `utility_box_01` bằng cùng converter static-GLB hiện có; không sửa GLB gốc.
- `TitanGLRenderer` tải mesh/texture mới và chọn mỗi variant tại một slot đã tồn tại. Số vị trí/instance scenery không đổi, renderer vẫn GLES, procedural fallbacks còn nguyên.
- Mở rộng converter và smoke test từ 3 lên 5 asset. Dữ liệu mới: `Barrel_01` 2.682 tris / 386.220-byte packed file; `utility_box_01` 4.404 tris / 634.188-byte packed file. Hai JPEG đều 512×512.
- Cập nhật catalog, manifest source, bản manifest bundle, performance note và QA `OPEN-06`; manifest APK copy trước đó thiếu ba trường runtime status của các asset đã tích hợp, hiện đã đồng bộ với bản nguồn.
- Ước lượng data-only cho năm VBO payload: 2.936.160 bytes (~2,80 MiB). Năm texture 512² có mipmaps: khoảng 6.990.505 bytes (~6,67 MiB) theo bộ đếm RGBA không nén integer trong renderer. Peak triangles của 6 imported instances nếu cùng hiển thị: 24.738; các giá trị này không phải số đo GPU/FPS.

## Chưa xác minh / QA giữ nguyên

Converter và asset metadata được kiểm tra ngoại tuyến. Chưa chạy Android build, emulator hoặc thiết bị thật trong phiên này (không có Gradle wrapper/Android SDK/ADB trong môi trường). Shader compile, culling/scale trên màn hình, GL errors, texture upload/memory, FPS, nhiệt độ và trải nghiệm trên Redmi 15 5G vẫn thuộc QA gate hiện hành `OPEN-06`; chưa đánh dấu device verified.

`text5.txt` là định hướng và nguồn gợi ý, không phải danh sách tất cả asset đã tải/được cấp phép/bắt buộc phải dùng. Phân loại trên chỉ áp dụng cho 18 record trong manifest; asset chưa tải hoặc nguồn chưa được xác thực không được tính là asset đã tích hợp.

## Stage 3 — 2026-11-28

| # | Asset / vị trí nguồn | Trạng thái gameplay hiện tại | Bằng chứng / lý do |
|---:|---|---|---|
| 19 | `plastic_crate_02` — `game_assets/processed/props/plastic_crate_02_1k.glb` | **Gameplay GLES; device QA pending** | CC0 1.0, 5.840 tris, 1 node/1 material; runtime `scenery/plastic_crate_02.mesh` + JPEG 512 thay hai crate procedural tại slot 0/3; fallback procedural còn nguyên; không tăng draw call. GLB gốc không bundle vào APK. |

Bổ sung ngoài renderer: font `Be Vietnam Pro` (OFL 1.1) thay bộ chữ body/title trong Compose vì ba font cũ thiếu 54–55 glyph tiếng Việt. Tổng asset gameplay GLES hiện là 6 mesh (trước Stage 3 là 5). Chưa build APK trong phiên này: JDK trên máy chỉ có JRE, thiếu `javac`; QA thiết bị vẫn thuộc `OPEN-06`.

## Stage 4 — 2026-11-28 (âm thanh)

- 9 cue OGG CC0 (`shoot_01`, `retro_laser_01`, `retro_explosion`, `terminal_01`, `beep_03`, `retro_beep_01`, `weird_05`, `retro_beep_02`, `explosion_01`) được `ProceduralAudioEngine` nạp từ `assets/sfx/` qua `SoundPool`.
- Cue không có file giữ nguyên tổng hợp PCM; nếu asset lỗi, engine tự quay lại tổng hợp.
- Tiêu chí "gameplay-integrated": âm thanh được gọi tại sự kiện gameplay qua `play(cue)`, không chỉ nằm trong APK. Kiểm thử tự động: `test_audio_assets.py`. Chưa nghe/đo trên Redmi 15 5G.

## Harvester V1 — 2026-11-28

| # | Asset | Trạng thái | Bằng chứng |
|---:|---|---|---|
| 20 | `barrel_03` — `game_assets/processed/props/barrel_03_1k.glb` | **Gameplay GLES (zone variant); device QA pending** | Poly Haven CC0, 1.473 tris, 1 node/1 material; lấy qua `harvest.py` (license GREEN), không tải lại khi chạy lần hai; runtime `scenery/barrel_03.mesh` + JPEG, dùng ở slot 4 cho `INDUSTRIAL_YARD`/`MILITARY_BUNKER`. Không thêm draw call. |

Harvester không tự đưa asset vào gameplay: mọi asset dừng ở `INBOX` cho đến khi được review, pack GLB, convert và gắn vào renderer như trường hợp `barrel_03`.

## V2.1 — Packaging split (2026-11-28)

`vanguard_modular_1k` và `portable_generator` là asset Lab-only, nay chỉ đóng gói trong debug (`app/src/debug/assets/models`). Release APK/AAB không chứa hai file này; 3 model còn lại và toàn bộ asset gameplay (scenery/sfx/font) vẫn nằm trong `main`. Manifest ghi `apk_build_scope: debug`; CI xác minh cả hai biến thể.
