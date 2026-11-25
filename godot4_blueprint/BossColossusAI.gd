extends Node
class_name BossColossusAI

enum State { IDLE, PATROL, PURSUE, ATTACK, TELEGRAPH_SLAM, DESTROYED }

@export var max_hp: float = 1600.0
var hp: float = 1600.0
var phase: int = 1
var current_state: int = State.PATROL

var weak_points := {
    "shoulder_plasma": 260.0,
    "chest_core": 320.0,
    "knee_joint": 260.0
}

func take_damage(amount: float, hit_zone: String) -> void:
    var multiplier := 1.0
    if weak_points.has(hit_zone) and weak_points[hit_zone] > 0.0:
        weak_points[hit_zone] = max(0.0, weak_points[hit_zone] - amount)
        multiplier = 1.65
    hp = max(0.0, hp - amount * multiplier)
    if hp < max_hp * 0.5 and phase == 1:
        phase = 2
    if hp <= 0.0:
        current_state = State.DESTROYED
