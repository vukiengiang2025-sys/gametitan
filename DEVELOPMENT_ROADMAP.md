# DEVELOPMENT ROADMAP — TITAN: LAST PILOT

- **PHASE 0 — PROJECT AUDIT:** Kiểm tra môi trường Android Gradle Kotlin/Compose và thiết lập `applicationId`, `app_name`, Icon thích ứng. *(Hoàn tất)*
- **PHASE 1 — CORE PROTOTYPE:** Khởi tạo Engine 3D OpenGL ES 3.0 thời gian thực (`TitanGLRenderer` + `ProceduralMeshBuilder`). *(Hoàn tất)*
- **PHASE 2 — HUMAN MODE:** Di chuyển, chạy nhanh, nhảy, cúi ẩn nấp (Stealth), lọt khe thông gió và nhặt vật liệu. *(Hoàn tất)*
- **PHASE 3 — FIRST TITAN & COCKPIT TRANSITION:** Chuyển cảnh camera vào khoang lái, điều khiển Titan Vanguard có quán tính và vũ khí. *(Hoàn tất)*
- **PHASE 4 — MECH FRAMEWORK:** Bộ sưu tập 5 lớp Mech, lưu trữ Room offline, hư hại 9 bộ phận độc lập, sửa chữa và ghép nối mô-đun có cập nhật 3D trực tiếp. *(Hoàn tất)*
- **PHASE 5 — ENEMY & BOSS AI:** Scout Drone, Hunter Bot, Assault Mech, Siege Walker và Boss XENON COLOSSUS đa pha có báo đòn và 3 điểm yếu. *(Hoàn tất)*
- **PHASE 6 — CAMPAIGN & NOVA:** 8 nhiệm vụ qua 5 phân khu thành phố, hệ thống hội thoại chiến thuật NOVA offline. *(Hoàn tất)*
- **PHASE 7 — GODOT 4 BLUEPRINTS:** Xuất bộ script GDScript 4.x (`godot4_blueprint/`) và tài liệu thiết kế/bản quyền CC0 (`ASSET_CATALOG.md`, `ASSET_LICENSES.md`). *(Hoàn tất)*
- **PHASE 8 — ANDROID OPTIMIZATION & VERIFICATION:** Preset Low/Medium/High, bảng đo FPS/Draw Calls/RAM, biên dịch APK và kiểm thử Robolectric. *(Hoàn tất)*
- **PHASE 9 — ASSET PIPELINE V1 (Stage 3):** Prop CC0 tĩnh thay placeholder, font tiếng Việt, manifest/license/catalog tự động, CI build APK. *(Hoàn tất — chờ QA thiết bị)*
- **PHASE 10 — AUDIO CC0 (Stage 4):** 9 cue âm thanh thật qua SoundPool + fallback tổng hợp + test license/mapping. *(Hoàn tất — chờ nghe trên thiết bị)*
- **PHASE 11 — VFX & PARTICLE BATCHING (Stage 5):** loại hạt spark/smoke/debris đã có; batch particle thành VBO đơn còn lại. *(Đang làm)*
- **PHASE 12 — STATIC WEAPON ATTACHMENT (Stage 6):** gắn mesh vũ khí tĩnh vào mech qua slot, dùng pipeline `TMSH`. *(Kế hoạch)*
- **PHASE 13 — SKELETAL LOADER (Stage 7):** đọc GLB có skin, CPU skinning tối thiểu, gate FPS trên Redmi 15 5G. *(Kế hoạch — rủi ro cao nhất)*
- **PHASE 14 — MATERIAL/VFX NÂNG CAO (Stage 8):** normal/emissive map, ETC2, billboard additive. *(Kế hoạch)*
- **PHASE 15 — ASSET HARVESTER V1:** CLI + adapter Poly Haven/ambientCG/OpenGameArt, license gate, dedupe, tải an toàn; asset thật đầu tiên `barrel_03` đã tích hợp. *(Hoàn tất — chờ QA thiết bị)*
- **PHASE 16 — ASSET INTELLIGENCE V2:** visual catalog (thumbnail/contact sheet/HTML), review state machine 8+4 trạng thái, scoring 0–100 có evidence, provider probe, library/APK audit. *(Hoàn tất — 44 test)*
- **PHASE 17 — PRODUCTION ASSET HYGIENE (V2.1):** tách 2 GLB Lab-only sang `app/src/debug/assets/models`, release không đóng gói; Lab lọc theo `BuildConfig.DEBUG`; CI có job kiểm tra packaging debug/release. *(Hoàn tất — 49 test)*

Chi tiết kỹ thuật và tiêu chí nghiệm thu: `docs/RENDERER_CAPABILITY_AND_ROADMAP.md`.
