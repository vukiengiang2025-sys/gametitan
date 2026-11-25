extends Node3D
class_name CameraSystem

enum CameraMode { THIRD_PERSON, COCKPIT, TOP_DOWN_TACTICAL }

@export var active_mode: int = CameraMode.THIRD_PERSON
@onready var cam: Camera3D = $Camera3D

var target_node: Node3D = null
var is_titan_target: bool = false

func set_camera_mode(new_mode: int) -> void:
    active_mode = new_mode

func set_target(node: Node3D, is_titan: bool) -> void:
    target_node = node
    is_titan_target = is_titan

func tween_to_cockpit(anchor: Transform3D, duration: float) -> void:
    var tw := create_tween()
    tw.tween_property(cam, "global_transform", anchor, duration)
    await tw.finished
    is_titan_target = true

func _process(delta: float) -> void:
    if target_node == null:
        return
    var p := target_node.global_position
    match active_mode:
        CameraMode.THIRD_PERSON:
            var dist := 13.5 if is_titan_target else 7.5
            var h := 6.2 if is_titan_target else 3.4
            cam.global_position = cam.global_position.lerp(p + Vector3(0, h, dist), 8.0 * delta)
            cam.look_at(p + Vector3(0, 2.5 if is_titan_target else 1.2, 0))
        CameraMode.COCKPIT:
            cam.global_position = p + Vector3(0, 4.2 if is_titan_target else 1.6, 0)
        CameraMode.TOP_DOWN_TACTICAL:
            var top_h := 32.0 if is_titan_target else 22.0
            cam.global_position = p + Vector3(0, top_h, 14.0)
            cam.look_at(p)
