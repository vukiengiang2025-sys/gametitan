extends Node
class_name MechCustomizationSystem

func can_equip(mech_class: String, module_data: Dictionary, damage_sys: MechDamageSystem, alien_tech_count: int) -> Dictionary:
    var slot: String = module_data.get("slot", "")
    if slot == "RIGHT_WEAPON" and damage_sys.is_destroyed(MechDamageSystem.Part.RIGHT_ARM):
        return { "ok": false, "reason": "Right Arm destroyed" }
    if not module_data.get("compatible_classes", []).has(mech_class):
        return { "ok": false, "reason": "Incompatible chassis socket" }
    if module_data.get("requires_adapter", false) and alien_tech_count <= 0:
        return { "ok": false, "reason": "Requires Alien Tech adapter" }
    return { "ok": true, "reason": "Compatible" }
