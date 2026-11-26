#!/usr/bin/env python3
"""
TITAN: LAST PILOT — Reproducible Blender 4.x Python Production Script for VANGUARD MK-IV.
Run externally via:
    blender --background --python game_assets/scripts/blender/build_vanguard_mech.py

NOTE: This script uses Blender's `bpy` / `mathutils` API. In environments where Blender
is not installed, `build_vanguard_mech.py` serves as the reproducible studio production
source while `game_assets/scripts/generate_vanguard_glb.py` assembles the runtime GLB directly.
"""

from __future__ import annotations

import math
import sys
from pathlib import Path

try:
    import bpy
    import mathutils
except ImportError as exc:
    print(
        "[ERROR] Blender `bpy` runtime not available in this Python interpreter.\n"
        "Execute using: blender --background --python game_assets/scripts/blender/build_vanguard_mech.py",
        file=sys.stderr,
    )
    raise SystemExit(1) from exc

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))
import vanguard_specs as specs  # noqa: E402

ROOT = Path(__file__).resolve().parents[3]
RAW_PARTS = ROOT / "game_assets" / "raw" / "mech_parts"
MAT_DIR = ROOT / "game_assets" / "processed" / "materials"
OUT_BLEND = ROOT / "game_assets" / "processed" / "mechs" / "vanguard_rigged.blend"
OUT_GLB = ROOT / "game_assets" / "processed" / "mechs" / "vanguard_blender_rigged.glb"


def clear_scene() -> None:
    bpy.ops.wm.read_factory_settings(use_empty=True)


def create_pbr_material(name: str, color_tint: tuple[float, float, float, float], metal_dir: Path | None, prefix: str | None, metallic: float, roughness: float, emission: tuple[float, float, float] | None = None) -> bpy.types.Material:
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Base Color"].default_value = color_tint
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    if metal_dir and prefix and (metal_dir / f"{prefix}_Color.jpg").exists():
        tex_coord = nt.nodes.new("ShaderNodeTexCoord")
        mapping = nt.nodes.new("ShaderNodeMapping")
        mapping.inputs["Scale"].default_value = (2.0, 2.0, 2.0)
        nt.links.new(tex_coord.outputs["UV"], mapping.inputs["Vector"])

        col_img = nt.nodes.new("ShaderNodeTexImage")
        col_img.image = bpy.data.images.load(str(metal_dir / f"{prefix}_Color.jpg"))
        mix = nt.nodes.new("ShaderNodeMix")
        mix.data_type = "RGBA"
        mix.blend_type = "MULTIPLY"
        mix.inputs["Factor"].default_value = 0.72
        mix.inputs["B"].default_value = color_tint
        nt.links.new(mapping.outputs["Vector"], col_img.inputs["Vector"])
        nt.links.new(col_img.outputs["Color"], mix.inputs["A"])
        nt.links.new(mix.outputs["Result"], bsdf.inputs["Base Color"])

        nor_path = metal_dir / f"{prefix}_NormalGL.jpg"
        if nor_path.exists():
            nor_img = nt.nodes.new("ShaderNodeTexImage")
            nor_img.image = bpy.data.images.load(str(nor_path))
            nor_img.image.colorspace_settings.name = "Non-Color"
            nor_map = nt.nodes.new("ShaderNodeNormalMap")
            nt.links.new(mapping.outputs["Vector"], nor_img.inputs["Vector"])
            nt.links.new(nor_img.outputs["Color"], nor_map.inputs["Color"])
            nt.links.new(nor_map.outputs["Normal"], bsdf.inputs["Normal"])

    if emission:
        bsdf.inputs["Emission Color"].default_value = (*emission, 1.0)
        bsdf.inputs["Emission Strength"].default_value = 4.0

    return mat


def add_beveled_armor_box(name: str, location: tuple[float, float, float], scale: tuple[float, float, float], bevel_width: float, mat: bpy.types.Material, parent: bpy.types.Object) -> bpy.types.Object:
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=location)
    obj = bpy.context.active_object
    obj.name = name
    obj.scale = scale
    bpy.ops.object.transform_apply(scale=True)
    bev = obj.modifiers.new(name="Bevel", type="BEVEL")
    bev.width = bevel_width
    bev.segments = 2
    bpy.ops.object.modifier_apply(modifier="Bevel")
    obj.data.materials.append(mat)
    obj.parent = parent
    return obj


def import_cc0_gltf_part(gltf_path: Path, target_name: str, parent: bpy.types.Object, location: tuple[float, float, float], scale: float, rotation_deg: tuple[float, float, float] = (0.0, 0.0, 0.0)) -> bpy.types.Object | None:
    if not gltf_path.exists():
        return None
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=str(gltf_path))
    imported = [o for o in bpy.data.objects if o not in before]
    holder = bpy.data.objects.new(target_name, None)
    bpy.context.collection.objects.link(holder)
    holder.parent = parent
    holder.location = location
    holder.scale = (scale, scale, scale)
    holder.rotation_euler = tuple(math.radians(a) for a in rotation_deg)
    for o in imported:
        if o.parent is None:
            o.parent = holder
    return holder


def create_armature_and_bake() -> bpy.types.Object:
    bpy.ops.object.armature_add(enter_editmode=True, location=(0, 0, 0))
    arm_obj = bpy.context.active_object
    arm_obj.name = "VANGUARD_ROOT"
    arm = arm_obj.data
    arm.edit_bones.remove(arm.edit_bones[0])

    # Create 9-part structural bones matching specs.BONE_NODES
    for key, info in specs.BONE_NODES.items():
        if key == "ROOT":
            continue
        bone = arm.edit_bones.new(info["name"])
        x, y, z = info["translation"]
        bone.head = (x, max(0.0, y), z)
        bone.tail = (x, max(0.0, y) + 0.35, z)

    bpy.ops.object.mode_set(mode="OBJECT")
    return arm_obj


def main() -> None:
    clear_scene()
    metal_dir = MAT_DIR / "Metal049A"
    plate_dir = MAT_DIR / "DiamondPlate008C"

    m_gunmetal = create_pbr_material("mat_chassis_gunmetal", (0.29, 0.33, 0.37, 1.0), metal_dir, "Metal049A_1K-JPG", 0.88, 0.42)
    m_armor = create_pbr_material("mat_armor_plate", (0.20, 0.25, 0.31, 1.0), plate_dir, "DiamondPlate008C_1K-JPG", 0.82, 0.48)
    m_accent = create_pbr_material("mat_hazard_accent", (0.85, 0.42, 0.15, 1.0), metal_dir, "Metal049A_1K-JPG", 0.62, 0.44)
    m_core = create_pbr_material("mat_energy_core", (0.0, 0.90, 1.0, 1.0), None, None, 0.10, 0.15, emission=(0.0, 0.9, 1.0))

    armature = create_armature_and_bake()

    # Build 9 named part groups with beveled hard-surface geometry + imported CC0 Poly Haven hardware
    torso = add_beveled_armor_box("VANGUARD_TORSO", (0.0, 3.65, 0.0), (2.25, 1.65, 1.45), 0.08, m_armor, armature)
    add_beveled_armor_box("VANGUARD_HEAD", (0.0, 4.95, -0.15), (0.76, 0.56, 0.82), 0.05, m_gunmetal, torso)
    add_beveled_armor_box("VANGUARD_ENERGY_CORE", (0.0, 3.70, -0.78), (0.62, 0.62, 0.24), 0.04, m_core, torso)
    back = add_beveled_armor_box("VANGUARD_BACK_EQUIPMENT", (0.0, 3.90, 0.95), (1.70, 1.45, 0.72), 0.06, m_gunmetal, torso)
    add_beveled_armor_box("VANGUARD_LEFT_ARM", (-1.58, 3.55, -0.10), (0.68, 1.75, 0.82), 0.05, m_armor, torso)
    r_arm = add_beveled_armor_box("VANGUARD_RIGHT_ARM", (1.58, 3.55, -0.10), (0.68, 1.75, 0.82), 0.05, m_armor, torso)
    add_beveled_armor_box("VANGUARD_WEAPONS", (1.76, 2.95, -1.05), (0.42, 0.44, 1.95), 0.04, m_accent, r_arm)
    add_beveled_armor_box("VANGUARD_LEFT_LEG", (-0.84, 1.45, 0.0), (0.76, 2.65, 0.92), 0.06, m_armor, armature)
    add_beveled_armor_box("VANGUARD_RIGHT_LEG", (0.84, 1.45, 0.0), (0.76, 2.65, 0.92), 0.06, m_armor, armature)

    # Mount real downloaded CC0 Poly Haven hardware onto VANGUARD sockets
    import_cc0_gltf_part(RAW_PARTS / "old_military_compressor" / "old_military_compressor_1k.gltf", "CC0_ReactorCanisters", back, (0.0, 0.1, 0.35), 0.65)
    import_cc0_gltf_part(RAW_PARTS / "modular_industrial_pipes_01" / "modular_industrial_pipes_01_1k.gltf", "CC0_CoolantPipes", back, (0.0, -0.3, 0.15), 0.45)
    import_cc0_gltf_part(RAW_PARTS / "power_box_01" / "power_box_01_1k.gltf", "CC0_TorsoPowerBox", torso, (0.85, 0.05, 0.45), 0.48)
    import_cc0_gltf_part(RAW_PARTS / "vintage_spacecraft_instrument" / "vintage_spacecraft_instrument_1k.gltf", "CC0_SensorAvionics", torso, (0.0, 1.28, -0.15), 0.40)

    # Export .blend and .glb
    OUT_BLEND.parent.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=str(OUT_BLEND))
    bpy.ops.export_scene.gltf(filepath=str(OUT_GLB), export_format="GLB", export_yup=True)
    print(f"[OK] Saved {OUT_BLEND} and {OUT_GLB}")


if __name__ == "__main__":
    main()
