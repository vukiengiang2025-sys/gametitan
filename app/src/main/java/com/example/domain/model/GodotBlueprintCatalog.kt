package com.example.domain.model

data class GodotBlueprintDoc(
    val id: String,
    val title: String,
    val category: String,
    val summaryVi: String,
    val codeOrSpec: String
)

object GodotBlueprintCatalog {
    val documents: List<GodotBlueprintDoc> = listOf(
        GodotBlueprintDoc(
            id = "gd_scene_tree",
            title = "Cây Scene Godot 4 & Kiến Trúc Mô-đun",
            category = "Architecture",
            summaryVi = "Cấu trúc node chuẩn Godot 4.3 cho cả Human Mode và Titan Mode dùng chung WorldManager 3D.",
            codeOrSpec = """
WorldRoot (Node3D) [WorldManager.gd]
├── DistrictEnvironment (Node3D)
│   ├── CityBlocks_Static (GridMap / StaticBody3D + LOD)
│   ├── HumanVents_Narrow (Area3D + CollisionShape3D)
│   ├── ResourceBeacons (Node3D[])
│   └── Lighting_Stylized (DirectionalLight3D + WorldEnvironment)
├── HumanPilot (CharacterBody3D) [HumanController.gd]
│   ├── PilotMesh_Rigged (Node3D)
│   └── StealthDetector (Area3D)
├── ActiveTitan (CharacterBody3D) [TitanController.gd]
│   ├── TitanSkeleton3D (Skeleton3D)
│   │   ├── HeadSocket -> HeadMesh [MechDamageSystem.gd]
│   │   ├── TorsoSocket -> TorsoMesh + CockpitHatch
│   │   ├── LeftArmSocket -> WeaponMount_L
│   │   ├── RightArmSocket -> WeaponMount_R
│   │   ├── LeftLegSocket / RightLegSocket
│   │   └── BackSocket -> Thruster/MissilePod
│   └── CockpitTrigger (Area3D)
├── EnemySpawner (Node3D) [EnemyAI.gd / BossAI.gd]
├── CameraRig (Node3D) [CameraSystem.gd]
│   └── Camera3D (ThirdPerson / Cockpit / TopDown)
└── MobileHUD_CanvasLayer [AndroidTouchHUD.gd]
            """.trimIndent()
        ),
        GodotBlueprintDoc(
            id = "gd_titan_controller",
            title = "TitanController.gd & Chuyển Cảnh Buồng Lái",
            category = "GDScript",
            summaryVi = "Điều khiển Titan với quán tính cơ học, chuyển đổi Human ↔ Titan và kiểm tra điều kiện hư hại bộ phận.",
            codeOrSpec = """
extends CharacterBody3D
class_name TitanController

@export var mech_data: MechResource
@onready var damage_sys: MechDamageSystem = ${'$'}MechDamageSystem
@onready var cam_sys: CameraSystem = get_node("/root/WorldRoot/CameraRig")

var pilot_inside: bool = false
var current_energy: float = 100.0

func enter_cockpit(human: HumanController) -> void:
    if pilot_inside: return
    pilot_inside = true
    human.set_physics_process(false)
    human.visible = false
    await cam_sys.tween_into_cockpit(${'$'}CockpitAnchor.global_transform, 1.2)
    AudioManager.play_sfx("cockpit_seal", global_position)

func exit_cockpit(human: HumanController) -> void:
    if not pilot_inside or not is_on_floor(): return
    pilot_inside = false
    human.global_position = ${'$'}ExitDropPoint.global_position
    human.visible = true
    human.set_physics_process(true)
    cam_sys.switch_target(human)

func _physics_process(delta: float) -> void:
    if not pilot_inside: return
    var mods := damage_sys.get_operational_modifiers()
    var input_dir := Input.get_vector("move_left", "move_right", "move_up", "move_down")
    var speed := mech_data.base_speed * mods.move_speed_mult
    velocity.x = move_toward(velocity.x, input_dir.x * speed, 28.0 * delta)
    velocity.z = move_toward(velocity.z, input_dir.y * speed, 28.0 * delta)
    if Input.is_action_just_pressed("jump") and is_on_floor() and mods.can_jump:
        velocity.y = mech_data.jump_force
    move_and_slide()
            """.trimIndent()
        ),
        GodotBlueprintDoc(
            id = "gd_damage_system",
            title = "MechDamageSystem.gd — Hư Hại 9 Bộ Phận",
            category = "GDScript",
            summaryVi = "Nguồn chân lý duy nhất (Single Authoritative State) đồng bộ gameplay, hoạt ảnh, VFX khói/lửa và HUD.",
            codeOrSpec = """
extends Node
class_name MechDamageSystem

enum Part { HEAD, TORSO, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, BACK, WEAPONS, CORE }
signal part_damaged(part: int, ratio: float, destroyed: bool)

var part_hp: Dictionary = {}
var part_max: Dictionary = {}

func apply_hit(part: int, raw_damage: float) -> void:
    var armor_mult := 1.55 if is_destroyed(Part.TORSO) else 1.0
    part_hp[part] = max(0.0, part_hp[part] - raw_damage * armor_mult)
    var ratio := part_hp[part] / part_max[part]
    emit_signal("part_damaged", part, ratio, part_hp[part] <= 0.01)

func is_destroyed(part: int) -> bool:
    return part_hp.get(part, 1.0) <= 0.01

func get_operational_modifiers() -> Dictionary:
    var legs_broken := int(is_destroyed(Part.LEFT_LEG)) + int(is_destroyed(Part.RIGHT_LEG))
    return {
        "move_speed_mult": 0.35 if legs_broken == 2 else (0.62 if legs_broken == 1 else 1.0),
        "can_jump": legs_broken == 0,
        "left_weapon_online": not is_destroyed(Part.LEFT_ARM),
        "right_weapon_online": not is_destroyed(Part.RIGHT_ARM) and not is_destroyed(Part.WEAPONS),
        "special_online": not is_destroyed(Part.CORE)
    }
            """.trimIndent()
        ),
        GodotBlueprintDoc(
            id = "gd_asset_licenses",
            title = "Danh Mục Tài Nguyên CC0 & Bản Quyền (Asset-First)",
            category = "Licenses",
            summaryVi = "Danh sách nguồn tài nguyên hợp pháp ưu tiên CC0 từ Kenney, Quaternius, Poly Haven, ambientCG và Freesound.",
            codeOrSpec = """
ASSET-FIRST POLICY & LICENSE LEDGER (TITAN: LAST PILOT)
------------------------------------------------------
1. Procedural Stylized 3D Armor & City Geometry (Built-in Kotlin GLES3)
   - Author: Studio Procedural Mesh Pipeline
   - License: Project Original (Zero external copyright risk)
2. Kenney Sci-Fi & Mecha Kit (Recommended External Godot Import)
   - Source: https://kenney.nl/assets (Space Kit / Modular Buildings)
   - License: CC0 1.0 Universal (Commercial OK, No attribution required)
3. Quaternius Ultimate Mech & Modular Sci-Fi Pack
   - Source: https://quaternius.com/
   - License: CC0 1.0 Universal (Commercial OK)
4. Poly Haven HDRIs & PBR Concrete/Metal Textures
   - Source: https://polyhaven.com/textures
   - License: CC0 1.0 Universal (Commercial OK)
5. ambientCG Industrial Metal & Battle Damage Maps
   - Source: https://ambientcg.com/
   - License: CC0 1.0 Universal (Commercial OK)
6. Freesound Mechanical Servo & Plasma SFX (Curated CC0 Filter)
   - Source: https://freesound.org/ (Filter: CC0 only)
   - Note: Môi trường sandbox không tải file ngoài tự động; danh sách link & quy trình kiểm duyệt bản quyền được lưu tại ASSET_CATALOG.md và ASSET_LICENSES.md.
            """.trimIndent()
        )
    )
}
