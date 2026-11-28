# ASSET GAP ANALYSIS — TITAN: LAST PILOT

**Ngày:** 2026-11-28
**Phạm vi:** kiến trúc Android GLES 3.0 (`app/`), thư viện CC0 (`game_assets/`), blueprint Godot 4 (`godot4_blueprint/`).
**Chính sách:** chỉ CC0 1.0; loại trừ QAL, Mixamo, Sketchfab non-CC0.

## 1. Ràng buộc kỹ thuật quyết định lựa chọn asset

| Ràng buộc | Bằng chứng | Hệ quả |
|---|---|---|
| Gameplay renderer là OpenGL ES 3.0, mesh đóng gói `TMSH` | `TitanGLRenderer.loadPackedMesh()`, `convert_static_glb_for_gles.py` | Chỉ nhận GLB tĩnh, 1 node gốc, POSITION/NORMAL/TEXCOORD_0, texture base color nhúng |
| Không có skeletal animation runtime | Không có loader skin/animation trong `app/src/main/java` | Model có rig/animation (vd. `vanguard_modular_1k.glb`) chỉ dùng được ở Filament Lab |
| Âm thanh tổng hợp thời gian thực | `ProceduralAudioEngine.kt` | File `.ogg` cần thêm loader + QA thiết bị mới |
| UI là Jetpack Compose | `ui/screens`, `ui/theme` | Icon dùng Material; asset UI ngoài chỉ cần khi vượt khả năng vector |
| Font hiện tại thiếu dấu tiếng Việt | Đo bằng fontTools: 54–55 glyph thiếu mỗi font | Cần font phủ đầy đủ tiếng Việt cho body text |

## 2. Khoảng trống theo loại tài nguyên

| # | Loại | Hiện trạng | Mức độ | Hành động trong đợt này |
|---|---|---|---|---|
| 1 | Prop môi trường tĩnh | 5 prop Poly Haven integrated; 2 slot crate còn procedural | Trung bình | **Đã lấp:** `plastic_crate_02` thay 2 crate procedural |
| 2 | Model Titan lớp 2–5 | Procedural mesh; GLB riêng chưa có | Cao | Để mở — cần GLB tĩnh hoặc bổ sung loader rig |
| 3 | Model Human Pilot | Hình người procedural | Trung bình | Để mở — ưu tiên GLB tĩnh 1 node, ngân sách < 8k tris |
| 4 | Enemy / Boss model | Procedural 4 lớp + boss | Thấp | Giữ procedural (nhất quán art direction) |
| 5 | Animation | Animation bằng code (procedural) | Cao | Bị chặn bởi kiến trúc; không thể tích hợp clip GLB |
| 6 | Âm thanh | Tổng hợp PCM + 9 cue OGG CC0 (Stage 4) | Trung bình | **Đã lấp một phần:** shoot/laser/explosion/beep/terminal; các cue còn lại giữ tổng hợp |
| 7 | VFX / particle | Hạt procedural theo graphics preset | Thấp | Giữ nguyên |
| 8 | Font tiếng Việt | 3 font OFL thiếu 54–55 glyph | Cao | **Đã lấp:** Be Vietnam Pro (OFL 1.1), phủ 100% glyph kiểm tra |
| 9 | Icon / HUD | Material Icons + 2 ảnh studio | Thấp | Không cần thay |
| 10 | PBR material | 4 bộ ambientCG staged, chưa bind | Trung bình | Chưa bind vì shader GLES không dùng đủ bộ map |

## 3. Nguồn đã kiểm tra trong môi trường này

| Nguồn | Kết quả | Ghi chú |
|---|---|---|
| Poly Haven API | 200 OK | Dùng cho crate; metadata + license CC0 xác thực |
| ambientCG | 200 OK | Đã có 4 bộ material từ trước |
| OpenGameArt | 200 OK | **Đã dùng:** pack 50 CC0 SFX của rubberduck (Stage 4) |
| Quaternius | 200 OK | Model sci-fi phần lớn có rig — chờ Stage 7 |
| Poly Pizza | 200 OK nhưng API trả 401 | Cần API key; không dùng |
| Kenney | 403 / timeout | Không truy cập được từ môi trường này |
| Freesound | Cần API key | Không dùng (không đăng ký tài khoản) |

## 4. Tiêu chí chọn asset (áp dụng trong đợt này)

1. CC0 1.0, có trang nguồn chính thức.
2. GLB tĩnh, 1 node gốc, transform đã bake.
3. ≤ 8.000 tam giác mỗi prop.
4. Thay thế đúng slot hiện có, không tăng draw call.
5. Có fallback procedural giữ nguyên.

## 5. Khoảng trống còn lại (roadmap)

- **Ưu tiên 1:** GLB tĩnh cho Human Pilot và 4 lớp Titan dự bị (cùng tiêu chí mục 4).
- **Ưu tiên 2:** ~~Gói âm thanh CC0 có nguồn tải trực tiếp~~ → đã làm Stage 4; còn thiếu ambient loop và footstep.
- **Ưu tiên 3:** Bind material PBR khi shader có đủ kênh.
- **Không làm:** thay enemy/boss procedural bằng model ngoài khi chưa có QA hình ảnh.
