"""
Shared VANGUARD MK-IV structural coordinates, 9-part node mapping,
socket anchors, and animation clip definitions used by both the Blender (bpy)
pipeline and the standalone glTF 2.0 Modular Mech Factory assembler.
Coordinate convention: +Y up, -Z forward, 1 unit = 1 meter.
"""

from __future__ import annotations

BONE_NODES = {
    "ROOT": {"name": "VANGUARD_ROOT", "parent": None, "translation": [0.0, 0.0, 0.0]},
    "TORSO": {"name": "VANGUARD_TORSO", "parent": "ROOT", "translation": [0.0, 2.92, 0.0]},
    "HEAD": {"name": "VANGUARD_HEAD", "parent": "TORSO", "translation": [0.0, 2.08, -0.10]},
    "ENERGY_CORE": {"name": "VANGUARD_ENERGY_CORE", "parent": "TORSO", "translation": [0.0, 0.85, -0.78]},
    "BACK_EQUIPMENT": {"name": "VANGUARD_BACK_EQUIPMENT", "parent": "TORSO", "translation": [0.0, 1.05, 0.82]},
    "LEFT_ARM": {"name": "VANGUARD_LEFT_ARM", "parent": "TORSO", "translation": [-1.52, 1.38, 0.0]},
    "RIGHT_ARM": {"name": "VANGUARD_RIGHT_ARM", "parent": "TORSO", "translation": [1.52, 1.38, 0.0]},
    "WEAPONS": {"name": "VANGUARD_WEAPONS", "parent": "RIGHT_ARM", "translation": [0.22, -1.05, -0.62]},
    "SHOULDER_POD": {"name": "VANGUARD_SHOULDER_POD", "parent": "TORSO", "translation": [1.28, 2.05, 0.12]},
    "LEFT_LEG": {"name": "VANGUARD_LEFT_LEG", "parent": "ROOT", "translation": [-0.82, 2.72, 0.0]},
    "LEFT_SHIN": {"name": "VANGUARD_LEFT_SHIN", "parent": "LEFT_LEG", "translation": [0.0, -1.32, 0.08]},
    "LEFT_FOOT": {"name": "VANGUARD_LEFT_FOOT", "parent": "LEFT_SHIN", "translation": [0.0, -1.18, -0.08]},
    "RIGHT_LEG": {"name": "VANGUARD_RIGHT_LEG", "parent": "ROOT", "translation": [0.82, 2.72, 0.0]},
    "RIGHT_SHIN": {"name": "VANGUARD_RIGHT_SHIN", "parent": "RIGHT_LEG", "translation": [0.0, -1.32, 0.08]},
    "RIGHT_FOOT": {"name": "VANGUARD_RIGHT_FOOT", "parent": "RIGHT_SHIN", "translation": [0.0, -1.18, -0.08]},
}

SOCKETS = {
    "SOCKET_WEAPON_L": {"parent": "VANGUARD_LEFT_ARM", "offset": [-0.30, -0.95, -0.35]},
    "SOCKET_WEAPON_R": {"parent": "VANGUARD_WEAPONS", "offset": [0.0, -0.05, -1.15]},
    "SOCKET_SHOULDER_POD": {"parent": "VANGUARD_SHOULDER_POD", "offset": [0.0, 0.28, -0.45]},
    "FX_CORE": {"parent": "VANGUARD_ENERGY_CORE", "offset": [0.0, 0.0, -0.18]},
    "FX_MUZZLE_R": {"parent": "VANGUARD_WEAPONS", "offset": [0.0, 0.0, -1.55]},
    "FX_THRUSTER_L": {"parent": "VANGUARD_BACK_EQUIPMENT", "offset": [-0.48, -0.42, 0.58]},
    "FX_THRUSTER_R": {"parent": "VANGUARD_BACK_EQUIPMENT", "offset": [0.48, -0.42, 0.58]},
}

NINE_PART_DAMAGE_MAP = {
    "HEAD": {
        "nodes": ["VANGUARD_HEAD"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": True,
        "penalty_summary": "Sensor accuracy reduced to 45%",
        "fx_socket": "VANGUARD_HEAD",
    },
    "TORSO": {
        "nodes": ["VANGUARD_TORSO"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": False,
        "penalty_summary": "Incoming hull damage multiplier x1.55",
        "fx_socket": "VANGUARD_TORSO",
    },
    "LEFT_ARM": {
        "nodes": ["VANGUARD_LEFT_ARM"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": False,
        "penalty_summary": "Left arm & shield mount disabled",
        "fx_socket": "SOCKET_WEAPON_L",
    },
    "RIGHT_ARM": {
        "nodes": ["VANGUARD_RIGHT_ARM"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": False,
        "penalty_summary": "Right weapon arm disabled",
        "fx_socket": "SOCKET_WEAPON_R",
    },
    "LEFT_LEG": {
        "nodes": ["VANGUARD_LEFT_LEG", "VANGUARD_LEFT_SHIN", "VANGUARD_LEFT_FOOT"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": False,
        "penalty_summary": "Move speed -32%, jump disabled if both legs lost",
        "fx_socket": "VANGUARD_LEFT_SHIN",
    },
    "RIGHT_LEG": {
        "nodes": ["VANGUARD_RIGHT_LEG", "VANGUARD_RIGHT_SHIN", "VANGUARD_RIGHT_FOOT"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": False,
        "penalty_summary": "Move speed -32%, jump disabled if both legs lost",
        "fx_socket": "VANGUARD_RIGHT_SHIN",
    },
    "BACK_EQUIPMENT": {
        "nodes": ["VANGUARD_BACK_EQUIPMENT"],
        "detachable_at_zero": True,
        "extinguish_emissive_at_zero": True,
        "penalty_summary": "Jump jets / dash thrusters offline",
        "fx_socket": "FX_THRUSTER_L",
    },
    "WEAPONS": {
        "nodes": ["VANGUARD_WEAPONS", "VANGUARD_SHOULDER_POD"],
        "detachable_at_zero": True,
        "extinguish_emissive_at_zero": False,
        "penalty_summary": "Autocannon & shoulder pod detached",
        "fx_socket": "FX_MUZZLE_R",
    },
    "ENERGY_CORE": {
        "nodes": ["VANGUARD_ENERGY_CORE"],
        "detachable_at_zero": False,
        "extinguish_emissive_at_zero": True,
        "penalty_summary": "Special ability locked; plasma glow dead",
        "fx_socket": "FX_CORE",
    },
}

ANIMATION_CLIPS = [
    {"name": "Idle", "duration": 2.4, "loop": True, "description": "Subtle heavy reactor breathing & micro-stabilizer sway"},
    {"name": "Walk", "duration": 1.2, "loop": True, "description": "Heavy bipedal march with knee piston articulation"},
    {"name": "Run", "duration": 0.76, "loop": True, "description": "Forward assault sprint with thruster pitch"},
    {"name": "Turn", "duration": 0.80, "loop": True, "description": "Torso-led rotational pivot step"},
    {"name": "Aim", "duration": 0.60, "loop": True, "description": "Shield brace + dual autocannon target lock"},
    {"name": "Shoot", "duration": 0.36, "loop": True, "description": "Crisp autocannon recoil kickback & chassis brace"},
    {"name": "Melee", "duration": 0.70, "loop": True, "description": "Sweeping left shield-bash strike"},
    {"name": "HeavyAttack", "duration": 1.10, "loop": True, "description": "Jump-assisted two-arm seismic smash"},
    {"name": "Stagger", "duration": 0.65, "loop": True, "description": "Asymmetric high-impact flinch recoil"},
    {"name": "Destroyed", "duration": 1.20, "loop": False, "description": "Knee buckle collapse & core shutdown"},
]
