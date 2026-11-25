# TECHNICAL ARCHITECTURE — TITAN: LAST PILOT

## 1. Dual Implementation Map (Android Runtime & Godot 4 Blueprint)

| Studio Module | Android Kotlin Implementation | Godot 4 GDScript Blueprint |
| :--- | :--- | :--- |
| **HumanController** | `GameSimulation.stepHuman()` | `godot4_blueprint/HumanController.gd` |
| **TitanController** | `GameSimulation.stepTitan()` | `godot4_blueprint/TitanController.gd` |
| **MechDamageSystem** | `MechCatalog.computeOperationalModifiers()` | `godot4_blueprint/MechDamageSystem.gd` |
| **MechCustomizationSystem** | `MechCatalog.validateCompatibility()` + `TitanGLRenderer.ensureMechMeshes()` | `godot4_blueprint/MechCustomizationSystem.gd` |
| **EnemyAI & BossAI** | `GameSimulation.stepEnemies()` | `godot4_blueprint/EnemyAI.gd` & `BossColossusAI.gd` |
| **CameraSystem** | `TitanGLRenderer.setupCamera()` (3rd / Cockpit / Top-Down) | `godot4_blueprint/CameraSystem.gd` |
| **NOVACompanion** | `MissionAndNovaCatalog.kt` | `godot4_blueprint/NOVACompanion.gd` |
| **SaveSystem** | `TitanDatabase` (Room SQLite) + `TitanRepository` | `godot4_blueprint/SaveSystem.gd` |
| **AudioManager** | `ProceduralAudioEngine.kt` | Godot `AudioServer` Buses |

## 2. Kiến Trúc Dữ Liệu Offline (Room Database)
- `pilot_profile`: Tài nguyên (`scrapMetal`, `energyCells`, `alienTech`, `repairKits`), cấp độ phi công, Mech đang triển khai.
- `mech_instances`: Lưu trữ độc lập HP của cả 9 bộ phận (`headHp` .. `energyCoreHp`), cấu hình 6 khe mô-đun (`headModuleId` .. `backModuleId`), trạng thái sở hữu (`ACTIVE`, `STORED`, `DAMAGED`, `LOCKED`).
- `owned_modules`: Kho linh kiện nhân loại & dung hợp ngoại lai đã chế tạo.
- `mission_progress`: Trạng thái mở khóa, hoàn thành, điểm cao và số sao cho 8 nhiệm vụ.
- `game_settings`: Góc nhìn Camera (`THIRD_PERSON`, `COCKPIT`, `TOP_DOWN_TACTICAL`), Preset đồ họa (`LOW`, `MEDIUM`, `HIGH`), độ nhạy cảm ứng, âm lượng từng bus, bảng FPS.

## 3. Pipeline Dựng Hình 3D OpenGL ES 3.0
- Định dạng Vertex chuẩn hóa: `[pos(3), normal(3), color(3), emissive(1)]` (40 bytes/vertex).
- Dynamic Mesh Rebuild: Khi người chơi lắp vũ khí mới trong Hangar hoặc bộ phận bị phá hủy trong trận, `TitanGLRenderer` tự động cập nhật bộ đệm khớp nối và ẩn/hiện phần tử bị phá hủy theo thời gian thực.
