# UNIVERSAL MILITARY SCI-FI ASSET LIBRARY (V1) — LIFECYCLE & RENDERER PROFILES

## 1. Vòng đời tài nguyên 7 bước (Asset Lifecycle)

1. **DISCOVER:** `python3 tools/asset_library_manager.py discover --source polyhaven|ambientcg --query <từ_khóa>` — truy vấn API thật, kiểm tra nhãn CC0 1.0 trước khi đề xuất.
2. **IMPORT:** `python3 tools/asset_library_manager.py import-candidate <file.json>` — kiểm tra bằng chứng bản quyền (`source_url`, `license_url`, `author`, `sha256`). Thiếu bằng chứng hoặc thuộc danh sách loại trừ (`QAL`, `Mixamo`, `CC-BY`) sẽ bị đưa vào `asset_library/quarantine/` và không bao giờ ghi đè `game_assets/raw/` hay `asset_library/source/`.
3. **PROCESS:** `game_assets/scripts/build_and_validate_assets.py` / `acquire_environment_cc0_packs.py` — đóng gói glTF + `.bin` + texture 1K nhúng thành chuẩn `.glb` 2.0 khép kín, lọc bỏ map DirectX `NormalDX`.
4. **VALIDATE:** `python3 tools/asset_library_manager.py audit` & `inspect-glb <file.glb>` — kiểm tra nhị phân JPEG/PNG (bắt buộc `<= 1024px`), PBR metallic-roughness, NormalGL, node/skeleton/animation clips, trùng lặp SHA-256 và ngân sách tam giác mobile.
5. **EXPORT PACKAGE:** `python3 tools/asset_library_manager.py export-package --project <VANGUARD_MK_IV|TITAN_LAST_PILOT|UNIVERSAL> --profile <android-gles3|android-filament|godot4> --mode <candidate|release>`
6. **DEVICE QA:** Kiểm thử thực tế trên thiết bị mục tiêu **Redmi 15 5G** theo `docs/qa/VANGUARD_DEVICE_TEST_CHECKLIST.md`.
7. **RELEASE:** Chỉ khi `projects/VANGUARD_MK_IV/approved/release_gate.json` có `"device_qa_passed": true` thì cổng phát hành APK mới mở cho các asset mới của TITAN.

## 2. Hồ sơ tương thích 3 Renderer (`asset_library/RENDERER_PROFILES.json`)

| Thuộc tính | `android-gles3` | `android-filament` | `godot4` |
|---|---|---|---|
| **Định dạng chính** | `.glb` / Procedural Mesh | `.glb` 2.0 (tự nhúng ảnh) | `.glb` + `.tres` + `.hdr` |
| **Texture tối đa** | `1024 x 1024` (1K) | `1024 x 1024` (1K) | `2048 x 2048` (mặc định 1K) |
| **Tam giác Prop / Hero** | `<= 15.000` / `<= 25.000` | `<= 15.000` / `<= 25.000` | `<= 30.000` / `<= 45.000` |
| **Chuẩn Normal Map** | `NormalGL` (OpenGL) | `NormalGL` (Filament) | `NormalGL` (Godot 4) |
| **Loại trừ bắt buộc** | `.hdr`, `.gltf` rời, `.tres`, `.blend`, `NormalDX` | `.hdr` thô (cần `cmgen` KTX), `.tres`, `.blend`, `NormalDX` | `.blend`, `.usdc`, `.mtlx`, `NormalDX` |
