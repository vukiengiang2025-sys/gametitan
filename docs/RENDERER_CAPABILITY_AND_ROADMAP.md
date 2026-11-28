# RENDERER CAPABILITY & ASSET PIPELINE ROADMAP

**Ngày:** 2026-11-28
**Mục tiêu:** xác định chính xác renderer GLES 3.0 hiện tại làm được gì, còn thiếu gì để có nhân vật 3D/rig/VFX đạt chất lượng thương mại, và lộ trình bổ sung **không đổi engine, không viết lại renderer**.

## 1. Năng lực hiện tại (đã xác minh trong mã nguồn)

| Hạng mục | Hiện trạng | Bằng chứng |
|---|---|---|
| API | OpenGL ES 3.0, một shader chương trình duy nhất | `TitanGLRenderer.kt` (`programId`, `glDrawArrays`) |
| Vertex runtime | `TMSH` 12 float/vertex: pos, normal, color, emissive, uv | `convert_static_glb_for_gles.py` |
| Ánh sáng | 1 directional light + ambient + fog theo khoảng cách | uniform `uLightDir`, fog 42–97 m |
| Material | Vertex color × base-color texture 512² | shader fragment |
| Texture | RGBA8888 + mipmap, không nén GPU | `loadBaseColorTexture` |
| Skinning / rig | **Không có** | không có loader joints/skin, không có bone matrix |
| Animation | Chỉ animation bằng code trên mesh procedural | `GameSimulation`, `ProceduralMeshBuilder` |
| Instancing | Không; mỗi mesh/particle = 1 draw call | `glDrawArrays` trong `drawMesh` |
| Particle | Cube procedural, 24–120 hạt theo preset | `drawBattlefieldDressing`, `sim.particles` |
| Post-processing | Không | không có FBO pass |
| Audio | SoundPool + 9 cue OGG CC0 + fallback tổng hợp | `ProceduralAudioEngine` |

## 2. Khoảng trống kỹ thuật để có nhân vật/rig/VFX thương mại

| # | Thiếu | Ảnh hưởng | Cần bổ sung |
|---|---|---|---|
| T1 | Loader skin/joint + animation sampler glTF | Không dùng được model có rig (Human, Enemy, Boss, Mech GLB) | Đọc `skins`, `JOINTS_0`, `WEIGHTS_0`, `animations`; tính ma trận joint mỗi frame |
| T2 | Shader có bone matrix | Không biến dạng lưới theo xương | Thêm uniform array `uJointMat[64]` hoặc CPU skinning cho model nhỏ |
| T3 | Material system | Chỉ base color; thiếu normal/roughness/emissive map | Mở rộng `TMSH` v2 + shader nhánh PBR-lite (1 normal + 1 emissive) |
| T4 | Texture compression | APK và VRAM tăng | ETC2/ASTC qua `sips`/`basisu`; ưu tiên ETC2 (GLES 3.0 bắt buộc hỗ trợ) |
| T5 | Instancing/batching particle | Draw call tăng tuyến tính theo hạt | `glDrawArraysInstanced` + VBO quad; hoặc CPU-batch thành một VBO |
| T6 | VFX billboard/additive | Hạt là cube, không có glow/smoke | Shader billboard + blend additive; atlas VFX |
| T7 | LOD | Chỉ có distance culling | LOD theo khoảng cách cho prop > 15k tris |
| T8 | Static attachment | Không gắn được vũ khí/model rời vào mech | Ma trận attach theo part + slot vũ khí |

## 3. Lộ trình nâng cấp (theo thứ tự an toàn)

### Stage 4 — Audio CC0 (đã làm trong đợt này)
- 9 cue OGG từ OpenGameArt CC0, fallback tổng hợp giữ nguyên.
- Tiêu chí đạt: test mapping/license tự động pass; APK build xanh trên CI.

### Stage 5 — VFX nhẹ, không đổi kiến trúc (đang làm)
- *(đã làm)* Thêm `ParticleKind`: `IMPACT`, `SPARK`, `SMOKE`, `DEBRIS`; smoke bay lên và nở dần, spark rơi nhanh và teo dần; va chạm đạn dùng spark, nổ lớn dùng smoke.
- *(chưa làm)* Gom particle thành 1 VBO batch mỗi frame — hiện vẫn 1 draw call/hạt.
- Tiêu chí: draw call particle ≤ 4 ở preset HIGH; FPS không giảm trên thiết bị.

### Stage 6 — Static attachment cho vũ khí
- Thêm slot `weapon` gắn mesh tĩnh vào tay phải mech theo ma trận part.
- Dùng pipeline `TMSH` hiện có, không cần rig.
- Tiêu chí: vũ khí thay đổi theo module; không tăng draw call quá 1/mech.

### Stage 7 — Loader skinning tối thiểu (thay đổi lớn nhất, có gate)
- Đọc GLB có skin, tối đa 32 joint, 1 animation clip/model.
- CPU skinning trước (đơn giản, đủ cho 1–3 model), chuyển GPU nếu FPS không đạt.
- Gate: prototype 1 model Human, đo trên Redmi 15 5G; chỉ mở rộng khi ≥ 30 FPS preset MEDIUM.
- Không đổi `TMSH`; thêm định dạng `TMSK` song song.

### Stage 8 — Material/VFX nâng cao
- `TMSH` v2 với normal map + emissive; ETC2; billboard VFX additive.

## 4. Mở rộng asset pipeline

| Việc | Công cụ | Trạng thái |
|---|---|---|
| Tải + kiểm tra CC0 | `acquire_*_cc0*.py`, `validate_glb` | Có |
| Pack glTF→GLB | `pack_gltf_to_glb` | Có |
| GLB tĩnh→GLES | `convert_static_glb_for_gles.py` | Có |
| Kiểm tra skin/multi-node | `validate_glb` (node_count) | Có một phần |
| Skinning→GLES | chưa có | Stage 7 |
| Audio CC0 | `sfx/` + mapping trong engine, test | Có (Stage 4) |
| Font tiếng Việt | fontTools check | Có |

## 5. Ngân sách hiệu năng Android (Redmi 15 5G)

- Tam giác scenery + prop: giữ dưới ~40k khi tất cả hiển thị.
- Nhân vật/mech: ≤ 15k tris mỗi thực thể ở preset MEDIUM.
- Draw call: mục tiêu ≤ 60 (hiện tại scenery + mech + enemy procedural).
- Texture: 512² cho prop, 1024² tối đa cho nhân vật; ETC2 từ Stage 8.
- APK: audio + font hiện thêm ~660 KB; ngân sách còn lại cho Stage 5–7 khoảng 15 MB.

## 6. Quy tắc giữ nguyên

- Không chuyển sang Filament/Vulkan/Unity/Godot cho runtime Android.
- Mọi thay đổi shader/format phải có fallback về đường dựng hiện tại.
- Không đưa asset chưa xác minh license vào build phát hành.
- QA thiết bị là điều kiện chuyển trạng thái `UNQA` → `VERIFIED`.
