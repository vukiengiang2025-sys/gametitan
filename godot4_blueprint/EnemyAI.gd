extends CharacterBody3D
class_name EnemyAI

enum AiState { IDLE, PATROL, DETECT, INVESTIGATE, PURSUE, ATTACK, DEFEND, RETREAT, DESTROYED }

@export var enemy_type: String = "HUNTER_BOT"
@export var max_hp: float = 220.0
@export var move_speed: float = 6.2
@export var attack_range: float = 24.0
@export var damage: float = 14.0

var hp: float
var ai_state: int = AiState.PATROL
var patrol_origin: Vector3
var patrol_angle: float = 0.0
var attack_cooldown: float = 0.0
var alert_timer: float = 0.0

signal enemy_destroyed(enemy_node: Node3D)

func _ready() -> void:
	hp = max_hp
	patrol_origin = global_position

func tick_ai(delta: float, target_pos: Vector3, is_human: bool, is_crouching: bool, space_state: PhysicsDirectSpaceState3D) -> void:
	if ai_state == AiState.DESTROYED:
		return
	attack_cooldown = max(0.0, attack_cooldown - delta)
	var dist := global_position.distance_to(target_pos)
	var detect_range := 11.0 if (is_human and is_crouching) else (22.0 if is_human else 36.0)
	var can_see := _has_line_of_sight(space_state, target_pos)

	match ai_state:
		AiState.IDLE, AiState.PATROL:
			patrol_angle += delta * 0.7
			var dest := patrol_origin + Vector3(cos(patrol_angle) * 5.5, 0.0, sin(patrol_angle) * 5.5)
			_move_toward(dest, move_speed * 0.45, delta)
			if dist <= detect_range and can_see:
				ai_state = AiState.INVESTIGATE if (is_human and is_crouching) else AiState.PURSUE
				alert_timer = 2.0
		AiState.INVESTIGATE:
			_move_toward(target_pos, move_speed * 0.55, delta)
			alert_timer -= delta
			if (dist <= 7.5 and can_see) or (not is_human and can_see) or (is_human and not is_crouching and can_see):
				ai_state = AiState.PURSUE
			elif alert_timer <= 0.0 and (not can_see or dist > 12.0):
				ai_state = AiState.PATROL
		AiState.DETECT, AiState.PURSUE:
			if not can_see and is_human and is_crouching:
				ai_state = AiState.INVESTIGATE
				alert_timer = 2.2
			elif dist <= attack_range and can_see:
				ai_state = AiState.ATTACK
			else:
				_move_toward(target_pos, move_speed, delta)
		AiState.ATTACK:
			if not can_see or dist > attack_range * 1.25:
				ai_state = AiState.PURSUE
			elif enemy_type == "SCOUT_DRONE" and hp / max_hp < 0.22:
				ai_state = AiState.RETREAT
			elif attack_cooldown <= 0.0:
				attack_cooldown = 1.75
				_fire_at(target_pos)
		AiState.RETREAT, AiState.DEFEND:
			var away := global_position + (global_position - target_pos).normalized() * 8.0
			_move_toward(away, move_speed * 1.15, delta)
			if dist > 26.0:
				ai_state = AiState.PATROL

func apply_damage(amount: float) -> void:
	if ai_state == AiState.DESTROYED:
		return
	hp = max(0.0, hp - amount)
	if hp <= 0.0:
		ai_state = AiState.DESTROYED
		emit_signal("enemy_destroyed", self)

func _has_line_of_sight(space_state: PhysicsDirectSpaceState3D, target_pos: Vector3) -> bool:
	var query := PhysicsRayQueryParameters3D.create(global_position + Vector3.UP * 1.5, target_pos + Vector3.UP * 1.0)
	var hit := space_state.intersect_ray(query)
	return hit.is_empty() or hit.position.distance_to(target_pos) < 1.5

func _move_toward(dest: Vector3, speed: float, _delta: float) -> void:
	var dir := (dest - global_position)
	dir.y = 0.0
	if dir.length() > 0.2:
		velocity.x = dir.normalized().x * speed
		velocity.z = dir.normalized().z * speed
		look_at(global_position + dir.normalized(), Vector3.UP)
		move_and_slide()

func _fire_at(_target_pos: Vector3) -> void:
	pass
