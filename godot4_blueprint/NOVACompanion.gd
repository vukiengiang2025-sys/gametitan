extends Node
class_name NOVACompanion

signal alert_broadcast(text: String)

func evaluate_context(is_human: bool, near_cockpit: bool, warnings: Array, boss_active: bool) -> void:
    if warnings.size() > 0:
        emit_signal("alert_broadcast", "NOVA WARNING: " + str(warnings[0]))
    elif is_human and near_cockpit:
        emit_signal("alert_broadcast", "NOVA: Cockpit link ready. Press Interact to board Titan.")
    elif boss_active:
        emit_signal("alert_broadcast", "NOVA: Colossus detected! Target glowing weak points.")
