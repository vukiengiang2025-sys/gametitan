# ASSET IMPORT REPORT — Stage 3

**Ngày:** 2026-11-28
**Kết quả:** 1 prop 3D CC0 tích hợp gameplay GLES + 1 họ font OFL phủ tiếng Việt. Build APK chưa xác minh (môi trường thiếu `javac`).

## 1. Tài nguyên đã tích hợp

### 1.1 `plastic_crate_02` — prop crate tĩnh

| Trường | Giá trị |
|---|---|
| Nguồn | https://polyhaven.com/a/plastic_crate_02 (Poly Haven) |
| Tác giả | Poly Haven contributor (xem `game_assets/manifests/stage3_crate_imports.json`) |
| License | CC0 1.0 Universal — thương mại, sửa đổi, đóng gói APK |
| Attribution | Không bắt buộc |
| Ngày tải | 2026-11-28 |
| GLB nguồn | `game_assets/processed/props/plastic_crate_02_1k.glb` (1.837.700 B, SHA-256 `0cbc8be3…c2033b0`) |
| Runtime mesh | `app/src/main/assets/scenery/plastic_crate_02.mesh` (840.972 B, SHA-256 `d32d69ad…999e11ec`) |
| Texture | `scenery/plastic_crate_02_mat0_base.jpg` 512×512 RGB, 56.103 B (SHA-256 `dd6f864b…705d477`) |
| Hình học | 5.840 tam giác, 4.744 vertex; unindexed 17.520 vertex runtime |
| Kích thước nguồn | 0,5055 × 0,2541 × 0,4055 m |
| Chỉnh sửa | Pack GLB; convert sang `TMSH`; texture JPEG 512 q88; scale runtime 3,4× đồng nhất |
| Vị trí tích hợp | `TitanGLRenderer.drawBattlefieldDressing()` slot 0 và 3 (2 crate trước đây là procedural) |
| Fallback | `supplyCrateMesh` procedural giữ nguyên |
| Draw calls | Không tăng (thay thế tại chỗ) |
| Trạng thái | `INTEGRATED_GAMEPLAY_GLES_UNQA` |

Ghi chú hiệu năng: 2 instance crate thêm 11.680 tam giác so với bản procedural, đưa đỉnh lý thuyết của scenery imported từ 24.738 lên khoảng 36.418 tam giác khi tất cả cùng hiển thị. Chưa đo FPS/GPU trên thiết bị.

### 1.2 Be Vietnam Pro — font body tiếng Việt

| Trường | Giá trị |
|---|---|
| Nguồn | https://github.com/google/fonts/tree/main/ofl/bevietnampro (Google Fonts) |
| License | SIL OFL 1.1 — dùng thương mại, nhúng APK; giữ license text |
| File | `res/font/be_vietnam_pro_regular.ttf` (132.948 B), `_medium.ttf` (135.980 B), `_bold.ttf` (140.300 B) |
| License text | `licenses/OFL-1.1-BeVietnamPro.txt` |
| Kiểm chứng | fontTools: 0 glyph tiếng Việt bị thiếu trong cả 3 weight (bộ 74 ký tự thử) |
| Tích hợp | `ui/theme/Type.kt`: `titleMedium`, `titleSmall`, `bodyLarge`, `bodyMedium` chuyển sang `BeVietnamProFontFamily` |
| Giữ nguyên | Orbitron cho display/headline, JetBrains Mono cho label |

## 2. Ứng viên bị loại

| Asset | Lý do |
|---|---|
| `wooden_military_crate` | 22.986 tam giác — vượt ngân sách prop mobile |
| `wooden_crate_02` | GLB 2 node — packer tĩnh chỉ nhận 1 root đã bake |
| `old_military_crate` | 10.476 tam giác — vượt ngưỡng 8k của đợt |
| Kenney audio | Nguồn không truy cập được (403/timeout) |
| Freesound CC0 | Cần API key; không đăng ký tài khoản |

File nguồn của 2 ứng viên bị loại được giữ tại `game_assets/raw/crates/_rejected/` để làm bằng chứng, không nằm trong manifest.

## 3. Kiểm thử đã chạy

| Kiểm tra | Kết quả |
|---|---|
| `python3 game_assets/scripts/acquire_stage3_crates_cc0.py` | OK — GLB hợp lệ, 1 node, 1 material, 5.840 tris |
| `python3 game_assets/scripts/convert_static_glb_for_gles.py` | OK — 6 asset, `plastic_crate_02.mesh` đúng định dạng `TMSH` |
| `python3 -m unittest game_assets/scripts/test_convert_static_glb_for_gles.py` | OK — 1 test, 6 asset |
| Glyph coverage font | OK — 0 missing |
| Gradle `:app:assembleDebug` | **Thất bại** — JDK trong máy chỉ có JRE, thiếu `javac`; không phải lỗi mã nguồn |
| QA thiết bị Redmi 15 5G | Chưa chạy |

## 4. Tài liệu đã cập nhật

- `docs/ASSET_GAP_ANALYSIS.md` (mới)
- `docs/ASSET_IMPORT_REPORT.md` (mới)
- `docs/ASSET_CATALOG.md`, `docs/ASSET_LICENSES.md` (phụ lục Stage 3)
- `ASSET_CATALOG.md`, `ASSET_LICENSES.md`, `ASSET_INTEGRATION_AUDIT.md`
- `game_assets/manifests/ASSET_MANIFEST.json` và bản sao trong APK assets (19 record)
- `game_assets/manifests/stage3_crate_imports.json` (mới)

## 5. Việc còn lại

1. Build APK trên máy có JDK đầy đủ hoặc qua GitHub Actions.
2. QA thiết bị: FPS, draw calls, texture upload, scale/hướng của crate tại slot 0/3.
3. Nếu QA đạt: đổi trạng thái `UNQA` → `VERIFIED`.

## 6. Stage 4 — Âm thanh CC0 (2026-11-28)

| Trường | Giá trị |
|---|---|
| Nguồn | https://opengameart.org/content/50-cc0-sci-fi-sfx |
| Tác giả | rubberduck (2018) |
| License | CC0 1.0 — thương mại, sửa đổi, nhúng APK |
| Archive gốc | `game_assets/raw/audio/sci-fi-sfx.zip` — 2.436.465 B, SHA-256 `7824c08e54b5b68d…` |
| Cue dùng | `shoot_01`, `retro_laser_01`, `retro_explosion`, `terminal_01`, `beep_03`, `retro_beep_01`, `weird_05`, `retro_beep_02`, `explosion_01` |
| Định dạng | OGG Vorbis, 44,1/48 kHz, stereo; tổng 252 KB trong APK |
| Tích hợp | `ProceduralAudioEngine`: 9 cue map sang `assets/sfx/*.ogg` qua `SoundPool`; cue không map giữ tổng hợp PCM |
| Fallback | Nếu asset thiếu/không mở được → tổng hợp như trước |
| Kiểm thử | `game_assets/scripts/test_audio_assets.py`: mapping ↔ file, header `OggS`, kích thước, license ledger, không có file thừa |
| Trạng thái | `INTEGRATED_GAMEPLAY_AUDIO_UNQA` — chưa nghe trên thiết bị |

Ghi chú: `STEP_HEAVY`, `RADIO_STATIC`, `SERVO_HISS` chưa có clip phù hợp trong pack nên giữ tổng hợp; ambient loop và footstep để Stage 5.

## 7. Harvester V1 + `barrel_03` (2026-11-28)

| Trường | Giá trị |
|---|---|
| Công cụ | `game_assets/scripts/harvest.py` (adapter Poly Haven, ambientCG, OpenGameArt) |
| Nguồn | https://polyhaven.com/a/barrel_03 — Poly Haven CC0 1.0 |
| Tác giả | Serhii Khromov |
| License gate | GREEN (CC0) — không cần attribution |
| Tải | 5 file (gltf, bin, 3 texture), 588 KB, tải 1 lần; lần 2 trả `ALREADY_HARVESTED` |
| GLB | `game_assets/processed/props/barrel_03_1k.glb` — 573.188 B, SHA-256 `ac47c9c9a377d591…` |
| Hình học | 1.473 tam giác, 1 node, 1 material; 0,634 × 0,931 × 0,639 m |
| Runtime | `scenery/barrel_03.mesh` (212.124 B) + JPEG 512² (47.477 B) |
| Tích hợp | Slot 4 trong `drawBattlefieldDressing`: zone `INDUSTRIAL_YARD`/`MILITARY_BUNKER` dùng `barrel_03`, zone khác dùng `barrel_01`; fallback procedural giữ nguyên |
| Trạng thái | `INTEGRATED_GAMEPLAY_GLES_UNQA` |
| Test | `test_harvester.py` 16 test + converter test cập nhật 8 asset; suite 28 test đạt |

Harvester đã chạy thật với 3 API/website chính thức; chưa có asset nào vượt license gate ngoài CC0.
