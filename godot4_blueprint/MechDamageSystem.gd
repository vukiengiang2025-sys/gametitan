extends Node
class_name MechDamageSystem

enum Part { HEAD, TORSO, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, BACK, WEAPONS, CORE }
signal part_damaged(part: int, ratio: float, destroyed: bool)

var hp: Dictionary = {}
var max_hp: Dictionary = {}

func _ready() -> void:
    for p in Part.values():
        max_hp[p] = 150.0
        hp[p] = 150.0

func apply_hit(part: int, raw_damage: float) -> void:
    var mult := 1.55 if is_destroyed(Part.TORSO) else 1.0
    hp[part] = max(0.0, hp[part] - raw_damage * mult)
    emit_signal("part_damaged", part, hp[part] / max_hp[part], is_destroyed(part))

func is_destroyed(part: int) -> bool:
    return hp.get(part, 1.0) <= 0.5

func get_operational_modifiers() -> Dictionary:
    var legs_broken := int(is_destroyed(Part.LEFT_LEG)) + int(is_destroyed(Part.RIGHT_LEG))
    return {
        "move_speed_mult": 0.35 if legs_broken == 2 else (0.62 if legs_broken == 1 else 1.0),
        "can_jump": legs_broken == 0,
        "left_weapon_online": not is_destroyed(Part.LEFT_ARM),
        "right_weapon_online": not is_destroyed(Part.RIGHT_ARM) and not is_destroyed(Part.WEAPONS),
        "special_online": not is_destroyed(Part.CORE),
        "sensor_accuracy": 0.45 if is_destroyed(Part.HEAD) else 1.0
    }
