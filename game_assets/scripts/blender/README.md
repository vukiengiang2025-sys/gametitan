# TITAN: LAST PILOT — Blender Production Scripts (`game_assets/scripts/blender/`)

- **`vanguard_specs.py`**: Defines exact node coordinates, 9-part `MechPartType` node table, sockets (`SOCKET_WEAPON_R`, `FX_CORE`, etc.), and 10 animation clips.
- **`build_vanguard_mech.py`**: Reproducible Blender 4.x (`bpy`) script that loads the verified CC0 1.0 Poly Haven sub-components (`old_military_compressor`, `modular_industrial_pipes_01`, `power_box_01`, `vintage_spacecraft_instrument`, `rusted_wheel_rim_01`) and ambientCG PBR textures (`Metal049A`, `DiamondPlate008C`), builds beveled hard-surface armor plates + Armature rig, saves `vanguard_rigged.blend`, and exports `.glb`.

### Running Externally on Linux Mint / Desktop
```bash
blender --background --python game_assets/scripts/blender/build_vanguard_mech.py
```

### Container Execution Note
Blender (`bpy`) is **not installed** in this cloud Android build container, so `build_vanguard_mech.py` was not executed by Blender here. Instead, `game_assets/scripts/generate_vanguard_glb.py` was **actually executed** in Python 3.11 stdlib to assemble and validate the runtime `vanguard_modular_1k.glb` (using the real downloaded CC0 PBR textures, extracted CC0 Poly Haven sub-meshes, chamfered hard-surface geometry, 9-part hierarchy, and all 10 glTF 2.0 keyframe animations).
