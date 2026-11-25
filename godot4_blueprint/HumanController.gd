extends CharacterBody3D
class_name HumanController

@export var walk_speed: float = 5.4
@export var sprint_speed: float = 8.2
@export var crouch_speed: float = 3.6
@export var jump_velocity: float = 9.5

var is_crouching: bool = false
var is_sprinting: bool = false
var nearby_titan: TitanController = null

func _physics_process(delta: float) -> void:
    if not is_on_floor():
        velocity.y -= 24.0 * delta

    if Input.is_action_just_pressed("crouch"):
        is_crouching = !is_crouching
        if is_crouching:
            is_sprinting = false

    var speed := crouch_speed if is_crouching else (sprint_speed if is_sprinting else walk_speed)
    var input_dir := Input.get_vector("move_left", "move_right", "move_up", "move_down")
    var move_vec := (transform.basis * Vector3(input_dir.x, 0, input_dir.y)).normalized()
    velocity.x = move_vec.x * speed
    velocity.z = move_vec.z * speed

    if Input.is_action_just_pressed("jump") and is_on_floor():
        velocity.y = jump_velocity

    if Input.is_action_just_pressed("interact") and nearby_titan != null:
        nearby_titan.enter_cockpit(self)

    move_and_slide()
