extends CharacterBody3D
class_name TitanController

@export var base_speed: float = 8.2
@export var jump_force: float = 10.5
@export var max_energy: float = 100.0

@onready var damage_system: MechDamageSystem = $MechDamageSystem
@onready var camera_system: CameraSystem = get_node("/root/WorldRoot/CameraRig")

var pilot_inside: bool = false
var current_energy: float = 100.0
var dash_cooldown: float = 0.0

func enter_cockpit(human: HumanController) -> void:
    if pilot_inside:
        return
    pilot_inside = true
    human.set_physics_process(false)
    human.visible = false
    await camera_system.tween_to_cockpit($CockpitAnchor.global_transform, 1.15)

func exit_cockpit(human: HumanController) -> void:
    if not pilot_inside or not is_on_floor():
        return
    pilot_inside = false
    human.global_position = $ExitDropPoint.global_position
    human.visible = true
    human.set_physics_process(true)
    camera_system.set_target(human, false)

func _physics_process(delta: float) -> void:
    if not pilot_inside:
        return
    dash_cooldown = max(0.0, dash_cooldown - delta)
    current_energy = min(max_energy, current_energy + 9.5 * delta)

    if not is_on_floor():
        velocity.y -= 26.0 * delta

    var mods := damage_system.get_operational_modifiers()
    var input_dir := Input.get_vector("move_left", "move_right", "move_up", "move_down")
    var target_vel := Vector3(input_dir.x, 0, input_dir.y).normalized() * base_speed * mods.move_speed_mult
    velocity.x = move_toward(velocity.x, target_vel.x, 18.0 * delta)
    velocity.z = move_toward(velocity.z, target_vel.z, 18.0 * delta)

    if Input.is_action_just_pressed("jump") and is_on_floor() and mods.can_jump:
        velocity.y = jump_force

    if Input.is_action_just_pressed("interact"):
        var human := get_node_or_null("/root/WorldRoot/HumanPilot")
        if human:
            exit_cockpit(human)

    move_and_slide()
